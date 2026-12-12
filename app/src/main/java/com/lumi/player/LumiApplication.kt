package com.lumi.player

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import com.lumi.player.data.AppContainer
import com.lumi.player.ui.components.LumiMotion
import com.lumi.player.ui.i18n.LumiLanguage
import com.lumi.player.ui.theme.LumiThemePreset
import com.lumi.player.ui.theme.setLumiPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class LumiApplication : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        // Tema y animaciones: se aplican antes de componer la primera pantalla
        // y reaccionan a cambios hechos desde Ajustes o el onboarding.
        setLumiPalette(effectivePreset())
        LumiMotion.enabled = !container.settings.reduceAnimations.state.value
        LumiLanguage.current = container.settings.language.state.value
        appScope.launch {
            combine(
                container.settings.theme.state,
                container.settings.autoTheme.state,
            ) { preset, auto -> effectivePreset(preset, auto) }
                .collect { setLumiPalette(it) }
        }
        appScope.launch {
            while (true) {
                delay(60_000L)
                setLumiPalette(effectivePreset())
            }
        }
        appScope.launch {
            container.settings.language.state.collect { LumiLanguage.current = it }
        }
        appScope.launch {
            container.settings.reduceAnimations.state.collect { LumiMotion.enabled = !it }
        }

        LumiNotifications.createChannels(this)
    }

    private fun effectivePreset(
        manual: LumiThemePreset = container.settings.theme.state.value,
        auto: Boolean = container.settings.autoTheme.state.value,
    ): LumiThemePreset {
        if (!auto) return manual
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return if (hour in 7..18) LumiThemePreset.CLARO else LumiThemePreset.OSCURO
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components { add(VideoFrameDecoder.Factory()) }
            .crossfade(true)
            .build()
    }
}
