package com.lumi.player.data

import android.content.Context
import android.content.SharedPreferences
import com.lumi.player.ui.theme.LumiThemePreset
import kotlinx.coroutines.flow.MutableStateFlow

enum class AppLanguage(val label: String, val nativeLabel: String, val code: String) {
    ES("Español", "Español", "es"),
    EN("English", "English", "en"),
    PT("Português", "Português", "pt"),
    KO("한국어", "한국어", "ko");

    companion object {
        fun fromName(name: String?): AppLanguage =
            entries.firstOrNull { it.name == name } ?: ES
    }
}

enum class VisualizerStyle(val label: String) {
    BARS("Barras"),
    WAVE("Onda"),
    DOTS("Puntos"),
}

/**
 * Ajustes persistentes de Lumi (SharedPreferences + StateFlow para Compose).
 */
class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("lumi_settings", Context.MODE_PRIVATE)

    inner class BoolPref(private val key: String, def: Boolean) {
        val state = MutableStateFlow(prefs.getBoolean(key, def))
        fun set(value: Boolean) {
            prefs.edit().putBoolean(key, value).apply()
            state.value = value
        }
    }

    inner class LongPref(private val key: String, def: Long) {
        val state = MutableStateFlow(prefs.getLong(key, def))
        fun set(value: Long) {
            prefs.edit().putLong(key, value).apply()
            state.value = value
        }
    }

    inner class FloatPref(private val key: String, def: Float) {
        val state = MutableStateFlow(prefs.getFloat(key, def))
        fun set(value: Float) {
            prefs.edit().putFloat(key, value).apply()
            state.value = value
        }
    }

    inner class StringPref(private val key: String, def: String) {
        val state = MutableStateFlow(prefs.getString(key, def) ?: def)
        fun set(value: String) {
            prefs.edit().putString(key, value).apply()
            state.value = value
        }
    }

    inner class StringSetPref(private val key: String, def: Set<String>) {
        val state = MutableStateFlow(prefs.getStringSet(key, def) ?: def)
        fun set(value: Set<String>) {
            prefs.edit().putStringSet(key, value).apply()
            state.value = value
        }
    }

    inner class EnumPref<T : Enum<T>>(
        private val key: String,
        private val default: T,
        private val parse: (String) -> T,
    ) {
        val state = MutableStateFlow(
            prefs.getString(key, null)?.let { runCatching { parse(it) }.getOrNull() } ?: default,
        )

        fun set(value: T) {
            prefs.edit().putString(key, value.name).apply()
            state.value = value
        }
    }

    // ---- Onboarding / apariencia -------------------------------------------
    val onboardingDone = BoolPref("onboarding_done", false)
    val language = EnumPref("language", AppLanguage.EN, AppLanguage::fromName)
    val autoTheme = BoolPref("auto_theme", false)
    val theme = EnumPref("theme", LumiThemePreset.ROSADO, LumiThemePreset::fromName)
    val reduceAnimations = BoolPref("reduce_animations", false)

    // ---- Biblioteca / archivos ---------------------------------------------
    val minDurationMs = LongPref("min_duration_ms", 0L)
    val maxDurationMs = LongPref("max_duration_ms", 0L)
    val strictMetadata = BoolPref("strict_metadata", false)
    val hideMessaging = BoolPref("hide_messaging", true)
    val excludedFolders = StringSetPref(
        "excluded_folders",
        setOf("WhatsApp", "Telegram", "Recordings"),
    )
    val showVideos = BoolPref("show_videos", true)

    // ---- Interfaz ----------------------------------------------------------
    val textScale = FloatPref("text_scale", 1.0f)
    val showMiniPlayer = BoolPref("show_mini_player", true)
    val continueListening = BoolPref("continue_listening", true)
    val lastQueueJson = StringPref("last_queue_json", "")
    val lastQueueIndex = LongPref("last_queue_index", 0L)
    val lastPositionMs = LongPref("last_position_ms", 0L)
    val showNavLabels = BoolPref("show_nav_labels", true)

    // ---- Reproductor --------------------------------------------------------
    val autoOpenPlayerOnVideo = BoolPref("auto_open_video", true)
    val keepScreenOnVideo = BoolPref("keep_screen_on_video", true)
    val showRemainingTime = BoolPref("show_remaining_time", false)
    val carouselEnabled = BoolPref("player_carousel", true)
    val marqueeEnabled = BoolPref("player_marquee", true)
    val dynamicPlayerBackground = BoolPref("player_dynamic_bg", true)
    val dynamicPalette = BoolPref("dynamic_palette", true)
    val crossfadeMs = LongPref("crossfade_ms", 0L)
    val volumeNormalization = BoolPref("volume_normalization", true)
    val sleepFadeOut = BoolPref("sleep_fade_out", true)
    val onlyWifiDownloads = BoolPref("only_wifi_downloads", false)
    val downloadsPaused = BoolPref("downloads_paused", false)
    val playbackSpeed = FloatPref("playback_speed", 1f)

    // ---- Visualizador -------------------------------------------------------
    val visualizerEnabled = BoolPref("viz_enabled", false)
    val visualizerStyle = EnumPref("viz_style", VisualizerStyle.BARS) { name ->
        runCatching { VisualizerStyle.valueOf(name) }.getOrDefault(VisualizerStyle.BARS)
    }
    val visualizerSensitivity = FloatPref("viz_sensitivity", 1f)

    // ---- Ahorro de batería --------------------------------------------------
    // Maestro + subopciones independientes. Todas apuntan a pantalla apagada
    // (o batería baja) y ninguna cambia cómo suena la música.
    val batterySaver = BoolPref("battery_saver", false)
    val batteryVisualizer = BoolPref("battery_visualizer", true)
    val batteryCleanAudio = BoolPref("battery_clean_audio", true)
    val batteryVideoAudioOnly = BoolPref("battery_video_audio_only", true)
    val batteryTimerEfficient = BoolPref("battery_timer_efficient", true)
    val batteryDownloadCare = BoolPref("battery_download_care", true)
    val batteryHeadphonePause = BoolPref("battery_headphone_pause", true)
    val batteryLongSession = BoolPref("battery_long_session", false)
    val batteryLongSessionMinutes = LongPref("battery_long_session_minutes", 180L)

    // ---- Actualizaciones ----------------------------------------------------
    val lastUpdateCheckAtMs = LongPref("last_update_check_ms", 0L)
    val dismissedUpdateCode = LongPref("dismissed_update_code", 0L)

    // ---- Estadísticas -------------------------------------------------------
    val cleanStats = BoolPref("clean_stats", true)

    fun finishOnboarding() = onboardingDone.set(true)
}
