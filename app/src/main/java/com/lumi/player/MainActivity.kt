package com.lumi.player

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumi.player.data.AppLanguage
import com.lumi.player.ui.LumiApp
import java.util.Locale
import com.lumi.player.ui.theme.LumiIsLight
import com.lumi.player.ui.theme.LumiTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        val language = runCatching {
            (newBase.applicationContext as LumiApplication)
                .container.settings.language.state.value
        }.getOrDefault(AppLanguage.EN)
        val locale = Locale(language.code)
        Locale.setDefault(locale)
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            LumiTheme {
                val isLight = LumiIsLight
                val view = LocalView.current
                if (!view.isInEditMode) {
                    SideEffect {
                        val window = (view.context as? Activity)?.window ?: return@SideEffect
                        WindowCompat.getInsetsController(window, view).apply {
                            isAppearanceLightStatusBars = isLight
                            isAppearanceLightNavigationBars = isLight
                        }
                    }
                }
                // Escala de texto global. Se lee del contenedor con fallback para
                // no romper previews ni contextos sin LumiApplication.
                val appContext = LocalContext.current.applicationContext
                val textScaleFlow = runCatching {
                    (appContext as LumiApplication).container.settings.textScale.state
                }.getOrNull()
                val textScaleFallback = remember { MutableStateFlow(1.0f) }
                val textScale by (textScaleFlow ?: textScaleFallback)
                    .collectAsStateWithLifecycle()
                val baseDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(
                        density = baseDensity.density,
                        fontScale = textScale,
                    ),
                ) {
                    LumiApp()
                }
            }
        }
    }
}
