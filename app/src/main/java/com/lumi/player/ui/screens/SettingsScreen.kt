package com.lumi.player.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumi.player.data.SettingsStore
import com.lumi.player.data.yt.EngineState
import com.lumi.player.ui.components.MonoLabel
import com.lumi.player.ui.i18n.tr
import com.lumi.player.ui.components.RoundIconButton
import com.lumi.player.ui.screens.settings.AdvancedSection
import com.lumi.player.ui.screens.settings.AppearanceSection
import com.lumi.player.ui.screens.settings.AudioSection
import com.lumi.player.ui.screens.settings.BatterySection
import com.lumi.player.ui.screens.settings.FilesSection
import com.lumi.player.ui.screens.settings.InterfaceSection
import com.lumi.player.ui.screens.settings.PlayerOptionsSection
import com.lumi.player.ui.screens.settings.SettingsSection
import com.lumi.player.ui.screens.settings.VisualizerSection
import com.lumi.player.ui.theme.LumiMuted
import com.lumi.player.ui.theme.LumiMutedDim
import com.lumi.player.ui.theme.LumiPink
import com.lumi.player.ui.theme.LumiSurfaceHigh
import com.lumi.player.ui.theme.LumiText
import com.lumi.player.ui.vm.LibraryUiState
import com.lumi.player.ui.vm.PlayerUiState

/**
 * Ajustes: lista de categorías (estilo "Settings" de otras apps) + subpantallas.
 */
@Composable
fun SettingsScreen(
    library: LibraryUiState,
    engine: EngineState,
    settings: SettingsStore,
    player: PlayerUiState,
    onBack: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRefreshLibrary: () -> Unit,
    onUpdateEngine: () -> Unit,
    onClearStats: () -> Unit,
    onClearFavorites: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    backupJsonProvider: suspend () -> String = { "" },
    restoreBackupJson: suspend (String) -> Boolean = { false },
    onAnalyzeLoudness: () -> Unit = {},
    loudnessScanProgress: String? = null,
    onCheckForUpdates: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val backupContext = LocalContext.current
    val backupScope = rememberCoroutineScope()
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            backupScope.launch {
                runCatching {
                    val json = backupJsonProvider()
                    backupContext.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            backupScope.launch {
                runCatching {
                    val text = backupContext.contentResolver
                        .openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                    if (!text.isNullOrBlank()) restoreBackupJson(text)
                }
            }
        }
    }
    var sectionName by remember { mutableStateOf<String?>(null) }
    val current = SettingsSection.entries.firstOrNull { it.name == sectionName }

    when (current) {
        null -> SettingsList(
            modifier = modifier,
            onBack = onBack,
            onSelect = { sectionName = it.name },
        )
        SettingsSection.APPEARANCE -> AppearanceSection(settings) { sectionName = null }
        SettingsSection.VISUALIZER -> VisualizerSection(settings) { sectionName = null }
        SettingsSection.AUDIO -> AudioSection(
            settings = settings,
            player = player,
            onBack = { sectionName = null },
            onSetSpeed = onSetSpeed,
            loudnessScanProgress = loudnessScanProgress,
            onAnalyzeLoudness = onAnalyzeLoudness,
        )
        SettingsSection.INTERFACE -> InterfaceSection(settings) { sectionName = null }
        SettingsSection.PLAYER -> PlayerOptionsSection(settings) { sectionName = null }
        SettingsSection.BATTERY -> BatterySection(settings) { sectionName = null }
        SettingsSection.FILES -> FilesSection(
            settings = settings,
            library = library,
            onBack = { sectionName = null },
            onRequestPermission = onRequestPermission,
            onOpenAppSettings = onOpenAppSettings,
            onRefreshLibrary = onRefreshLibrary,
        )
        SettingsSection.ADVANCED -> AdvancedSection(
            settings = settings,
            library = library,
            engine = engine,
            onBack = { sectionName = null },
            onRequestPermission = onRequestPermission,
            onOpenAppSettings = onOpenAppSettings,
            onUpdateEngine = onUpdateEngine,
            onClearStats = onClearStats,
            onClearFavorites = onClearFavorites,
            onExportBackup = { exportLauncher.launch("lumi-backup.json") },
            onImportBackup = {
                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onCheckForUpdates = onCheckForUpdates,
        )
    }
}

@Composable
private fun SettingsList(
    modifier: Modifier,
    onBack: () -> Unit,
    onSelect: (SettingsSection) -> Unit,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 30.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundIconButton(
                    icon = Icons.Rounded.ArrowBack,
                    contentDescription = tr("Volver"),
                    onClick = onBack,
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    MonoLabel(text = tr("Ajustes"), color = LumiPink)
                    Text(
                        text = tr("Configuración"),
                        style = MaterialTheme.typography.headlineMedium,
                        color = LumiText,
                    )
                }
            }
            Spacer(Modifier.size(18.dp))
        }

        items(SettingsSection.entries) { section ->
            SettingsCategoryRow(
                section = section,
                onClick = { onSelect(section) },
            )
            Spacer(Modifier.size(4.dp))
        }

        item {
            Spacer(Modifier.size(16.dp))
            Text(
                text = tr("Lumi · reproductor local + descargas"),
                style = MaterialTheme.typography.labelSmall,
                color = LumiMutedDim,
            )
        }
    }
}

@Composable
private fun SettingsCategoryRow(
    section: SettingsSection,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(LumiSurfaceHigh.copy(alpha = 0.4f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(LumiPink.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                section.icon,
                contentDescription = null,
                tint = LumiPink,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = tr(section.title),
                style = MaterialTheme.typography.titleLarge,
                color = LumiText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = tr(section.subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = LumiMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = LumiMutedDim,
            modifier = Modifier.size(20.dp),
        )
    }
}
