package com.lumi.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.media3.common.Player
import com.github.takahirom.roborazzi.captureRoboImage
import com.lumi.player.data.SettingsStore
import com.lumi.player.data.db.DownloadEntity
import com.lumi.player.data.model.DownloadKind
import com.lumi.player.data.model.DownloadStatus
import com.lumi.player.data.model.LibraryFilters
import com.lumi.player.data.model.Track
import com.lumi.player.data.model.TrackSource
import com.lumi.player.data.model.YtResult
import com.lumi.player.data.stats.ArtistStat
import com.lumi.player.data.stats.DayBar
import com.lumi.player.data.stats.StatsPeriod
import com.lumi.player.data.stats.StatsSummary
import com.lumi.player.data.stats.TrackStat
import com.lumi.player.data.yt.EnginePhase
import com.lumi.player.data.yt.EngineState
import com.lumi.player.ui.components.LumiBackground
import com.lumi.player.ui.components.LumiBottomBar
import com.lumi.player.ui.components.LumiMotion
import com.lumi.player.ui.components.MiniPlayer
import com.lumi.player.ui.components.TabSpec
import com.lumi.player.ui.screens.DownloadsScreen
import com.lumi.player.ui.screens.LibraryScreen
import com.lumi.player.ui.screens.MoreScreen
import com.lumi.player.ui.screens.PlayerScreen
import com.lumi.player.ui.screens.SearchScreen
import com.lumi.player.ui.screens.SettingsScreen
import com.lumi.player.ui.screens.settings.AppearanceSection
import com.lumi.player.ui.screens.settings.FilesSection
import com.lumi.player.ui.screens.StatsScreen
import com.lumi.player.ui.onboarding.OnboardingModal
import com.lumi.player.ui.theme.LumiTheme
import com.lumi.player.ui.vm.LibraryCounts
import com.lumi.player.ui.vm.LibraryUiState
import com.lumi.player.ui.vm.PermissionSnapshot
import com.lumi.player.ui.vm.PlayerUiState
import com.lumi.player.ui.vm.SearchUiState
import com.lumi.player.ui.vm.StatsUiState
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Genera capturas reales de las pantallas de Lumi en la JVM (sin emulador):
 * Robolectric + Roborazzi renderizan Compose a PNG en `app/build/screenshots/`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w390dp-h844dp-xhdpi")
class ScreenshotTest {

    @Before
    fun freezeLoopAnimations() {
        // El glow del orbe y las barras "sonando" animan en bucle; sin esto el hilo
        // principal de Robolectric nunca queda en reposo y la captura se colgaría.
        LumiMotion.enabled = false
    }

    @Test
    fun more() = capture("more.png") {
        MoreScreen(
            onOpenStats = {},
            onOpenDownloads = {},
            onOpenSettings = {},
        )
    }

    @Test
    fun library() = capture("library.png") {
        LibraryScreen(
            library = libraryState(),
            player = playingState(),
            onRequestPermission = {},
            onOpenAppSettings = {},
            onRefresh = {},
            onOpenSearch = {},
            onSetQuery = {},
            onSetType = {},
            onSetSort = {},
            onClearFilters = {},
            onPlayTrack = {},
            onToggleFavorite = {},
        )
    }

    @Test
    fun youtube() = capture("youtube.png") {
        SearchScreen(
            search = SearchUiState(),
            engine = readyEngine(),
            onPrepareEngine = {},
            onUpdateEngine = {},
            onQueryChange = {},
            onSearch = {},
            onClearResults = {},
            onDownload = { _, _ -> },
        )
    }

    @Test
    fun youtubeResults() = capture("youtube-results.png") {
        SearchScreen(
            search = SearchUiState(
                query = "lofi chill",
                hasSearched = true,
                results = sampleResults(),
            ),
            engine = readyEngine(),
            onPrepareEngine = {},
            onUpdateEngine = {},
            onQueryChange = {},
            onSearch = {},
            onClearResults = {},
            onDownload = { _, _ -> },
        )
    }

    @Test
    fun downloads() = capture("downloads.png") {
        DownloadsScreen(
            downloads = sampleDownloads(),
            engine = readyEngine(),
            onUpdateEngine = {},
            onCancel = {},
            onRetry = {},
            onDelete = {},
            onPlayEntity = {},
            onOpenSearch = {},
        )
    }

    @Test
    fun stats() = capture("stats.png") {
        StatsScreen(
            stats = statsState(),
            onSetPeriod = {},
        )
    }

    @Test
    fun player() = capture("player.png") {
        val state = playingState()
        PlayerScreen(
            state = state,
            controller = null,
            favoriteKeys = setOf(state.current!!.key),
            onClose = {},
            onTogglePlay = {},
            onNext = {},
            onPrevious = {},
            onSeek = {},
            onToggleFavorite = {},
            onToggleShuffle = {},
            onCycleRepeat = {},
            onSeekQueue = {},
        )
    }

    @Test
    fun settings() = capture("settings.png") {
        val context = LocalContext.current
        val store = remember(context) { SettingsStore(context) }
        SettingsScreen(
            library = libraryState(),
            engine = readyEngine(),
            settings = store,
            player = PlayerUiState(ready = true),
            onBack = {},
            onRequestPermission = {},
            onOpenAppSettings = {},
            onRefreshLibrary = {},
            onUpdateEngine = {},
            onClearStats = {},
            onClearFavorites = {},
            onSetSpeed = {},
        )
    }

    @Test
    fun onboarding() = capture("onboarding.png") {
        val context = LocalContext.current
        val store = remember(context) { SettingsStore(context) }
        OnboardingModal(settings = store)
    }

    @Test
    fun settingsThemes() = capture("settings-themes.png") {
        val context = LocalContext.current
        val store = remember(context) { SettingsStore(context) }
        AppearanceSection(settings = store, onBack = {})
    }

    @Test
    fun settingsFiles() = capture("settings-files.png") {
        val context = LocalContext.current
        val store = remember(context) { SettingsStore(context) }
        FilesSection(
            settings = store,
            library = libraryState(),
            onBack = {},
            onRequestPermission = {},
            onOpenAppSettings = {},
            onRefreshLibrary = {},
        )
    }

    private fun capture(name: String, content: @Composable () -> Unit) {
        captureRoboImage("build/screenshots/$name") {
            LumiTheme {
                Box(Modifier.fillMaxSize()) {
                    LumiBackground()
                    content()
                }
            }
        }
    }

    private val screenshotTabs = listOf(
        TabSpec("home", "Inicio", Icons.Rounded.Home),
        TabSpec("library", "Música", Icons.Rounded.LibraryMusic),
        TabSpec("search", "YouTube", Icons.Rounded.SmartDisplay),
        TabSpec("downloads", "Descargas", Icons.Rounded.Download),
        TabSpec("stats", "Stats", Icons.Rounded.BarChart),
    )

    private fun track(
        key: String,
        title: String,
        artist: String,
        durationMs: Long,
        isVideo: Boolean = false,
        dateAddedSec: Long = 1_764_000_000L,
    ) = Track(
        key = key,
        uri = "content://media/external/$key",
        title = title,
        artist = artist,
        album = "Lumi Sessions",
        durationMs = durationMs,
        isVideo = isVideo,
        artworkUri = null,
        dateAddedSec = dateAddedSec,
        sizeBytes = 8_400_000L,
        source = if (key.startsWith("dl")) TrackSource.DOWNLOAD else TrackSource.LOCAL,
    )

    private fun sampleTracks() = listOf(
        track("local:1", "Estrella fugaz", "Los Nubes", 204_000L, dateAddedSec = 1_764_500_000L),
        track("local:2", "Noche rosa", "Lumi Sessions", 242_000L, dateAddedSec = 1_764_400_000L),
        track("local:3", "Café de medianoche", "Banda Aurora", 178_000L, dateAddedSec = 1_764_300_000L),
        track("local:4", "Live en el estudio", "Canal Lumi", 751_000L, isVideo = true, dateAddedSec = 1_764_200_000L),
        track("local:5", "Viento sur", "Marina Ríos", 227_000L, dateAddedSec = 1_764_100_000L),
        track("dl:1", "Ritmo suave (MP3)", "DJ Sol", 310_000L, dateAddedSec = 1_764_600_000L),
        track("dl:2", "Video: Atardecer (MP4)", "Canal Lumi", 431_000L, isVideo = true, dateAddedSec = 1_764_650_000L),
    )

    private fun libraryState(): LibraryUiState {
        val tracks = sampleTracks()
        val favorites = setOf("local:2", "dl:1")
        return LibraryUiState(
            allTracks = tracks,
            tracks = tracks,
            filters = LibraryFilters(),
            favoriteKeys = favorites,
            isScanning = false,
            scanError = null,
            lastScanAt = System.currentTimeMillis(),
            permissions = PermissionSnapshot(audio = true, video = true),
            counts = LibraryCounts(
                total = tracks.size,
                audio = tracks.count { !it.isVideo },
                video = tracks.count { it.isVideo },
                downloads = tracks.count { it.source == TrackSource.DOWNLOAD },
                favorites = tracks.count { it.key in favorites },
            ),
        )
    }

    private fun playingState(): PlayerUiState {
        val tracks = sampleTracks()
        val current = tracks.first()
        return PlayerUiState(
            ready = true,
            current = current,
            isPlaying = true,
            isBuffering = false,
            positionMs = 74_000L,
            durationMs = current.durationMs,
            shuffle = true,
            repeatMode = Player.REPEAT_MODE_ALL,
            queue = tracks,
            currentIndex = 0,
            hasNext = true,
            hasPrevious = false,
        )
    }

    private fun statsState(): StatsUiState {
        val tracks = sampleTracks()
        val summary = StatsSummary(
            totalListenedMs = 7_500_000L,
            totalPlays = 42,
            uniqueTracks = 17,
            favoritesCount = 6,
            activeDays = 5,
            topTracks = tracks.take(5).mapIndexed { index, t ->
                TrackStat(
                    trackKey = t.key,
                    title = t.title,
                    artist = t.artist,
                    isVideo = t.isVideo,
                    listenedMs = 1_800_000L - index * 260_000L,
                    plays = 12 - index,
                )
            },
            topArtists = listOf(
                ArtistStat("Los Nubes", 2_100_000L, 14),
                ArtistStat("Lumi Sessions", 1_640_000L, 11),
                ArtistStat("Marina Ríos", 1_120_000L, 8),
                ArtistStat("Banda Aurora", 780_000L, 6),
                ArtistStat("DJ Sol", 540_000L, 4),
            ),
            daily = listOf(
                DayBar("L", 2_400_000L, 0L),
                DayBar("M", 900_000L, 0L),
                DayBar("M", 1_500_000L, 0L),
                DayBar("J", 0L, 0L),
                DayBar("V", 1_800_000L, 0L),
                DayBar("S", 3_600_000L, 0L),
                DayBar("D", 1_200_000L, 0L),
            ),
        )
        return StatsUiState(
            period = StatsPeriod.WEEK,
            summary = summary,
            hasAnyData = true,
        )
    }

    private fun sampleResults() = listOf(
        YtResult("abc12345678", "lofi chill beats to relax and study", "Lofi Girl", 3_625, null),
        YtResult("def12345678", "AURORA - Runaway (Official Video)", "AURORA", 250, null),
        YtResult("ghi12345678", "Jazz café • rainy night mix", "Café Records", 5_412, null),
    )

    private fun readyEngine() = EngineState(
        phase = EnginePhase.READY,
        version = "2026.12.06",
        message = null,
        lastUpdatedAt = System.currentTimeMillis(),
    )

    private fun sampleDownloads(): List<DownloadEntity> {
        val now = System.currentTimeMillis()
        return listOf(
            DownloadEntity(
                id = "d1",
                videoId = "abc12345678",
                url = "https://www.youtube.com/watch?v=abc12345678",
                title = "lofi chill beats to relax and study",
                uploader = "Lofi Girl",
                durationSec = 3_625,
                thumbnailUrl = null,
                kind = DownloadKind.AUDIO,
                quality = "MP3",
                status = DownloadStatus.DOWNLOADING,
                progress = 42,
                etaSeconds = 65,
                createdAt = now - 60_000,
                updatedAt = now,
            ),
            DownloadEntity(
                id = "d2",
                videoId = "def12345678",
                url = "https://www.youtube.com/watch?v=def12345678",
                title = "AURORA - Runaway (Official Video)",
                uploader = "AURORA",
                durationSec = 250,
                thumbnailUrl = null,
                kind = DownloadKind.VIDEO,
                quality = "720p",
                status = DownloadStatus.COMPLETED,
                progress = 100,
                etaSeconds = 0,
                savedUri = "content://media/external/video/media/42",
                artworkPath = null,
                createdAt = now - 600_000,
                updatedAt = now - 300_000,
            ),
            DownloadEntity(
                id = "d3",
                videoId = "ghi12345678",
                url = "https://www.youtube.com/watch?v=ghi12345678",
                title = "Jazz café • rainy night mix",
                uploader = "Café Records",
                durationSec = 5_412,
                thumbnailUrl = null,
                kind = DownloadKind.AUDIO,
                quality = "MP3",
                status = DownloadStatus.FAILED,
                progress = 17,
                etaSeconds = 0,
                error = "YouTube no respondió. Probá de nuevo o actualizá el motor.",
                createdAt = now - 900_000,
                updatedAt = now - 600_000,
            ),
        )
    }
}
