package com.lumi.player.data

import android.content.Context
import com.lumi.player.data.db.LumiDatabase
import com.lumi.player.data.repo.CollectionsRepository
import com.lumi.player.data.repo.DownloadRepository
import com.lumi.player.data.repo.FavoritesRepository
import com.lumi.player.data.repo.LoudnessRepository
import com.lumi.player.data.repo.StatsRepository

class AppContainer(context: Context) {
    val settings = SettingsStore(context)
    val database: LumiDatabase = LumiDatabase.build(context)
    val favorites = FavoritesRepository(database.favoriteDao())
    val collections = CollectionsRepository(
        database.artistProfileDao(),
        database.tagDao(),
        database.songTagDao(),
        database.playlistDao(),
        database.playlistTrackDao(),
    )
    val stats = StatsRepository(database.playEventDao())
    val loudness = LoudnessRepository(database.trackGainDao())
    val downloads = DownloadRepository(
        context.applicationContext,
        database.downloadDao(),
        onlyWifi = { settings.onlyWifiDownloads.state.value },
        paused = { settings.downloadsPaused.state.value },
        setPaused = { settings.downloadsPaused.set(it) },
        batteryCare = {
            settings.batterySaver.state.value && settings.batteryDownloadCare.state.value
        },
    )
}
