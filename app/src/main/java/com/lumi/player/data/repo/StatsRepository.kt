package com.lumi.player.data.repo

import com.lumi.player.data.db.PlayEventDao
import com.lumi.player.data.db.PlayEventEntity
import com.lumi.player.data.db.toListeningEvent
import com.lumi.player.data.stats.ListeningEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class StatsRepository(private val dao: PlayEventDao) {
    val events: Flow<List<ListeningEvent>> = dao.observeAll().map { rows ->
        rows.map { it.toListeningEvent() }
    }

    suspend fun startEvent(
        trackKey: String,
        title: String,
        artist: String,
        isVideo: Boolean,
        durationMs: Long,
        startedAt: Long,
    ): Long = dao.insert(
        PlayEventEntity(
            trackKey = trackKey,
            title = title,
            artist = artist,
            isVideo = isVideo,
            playedAt = startedAt,
            listenedMs = 0,
            durationMs = durationMs,
        ),
    )

    suspend fun updateListened(id: Long, listenedMs: Long) {
        dao.updateListened(id, listenedMs)
    }

    suspend fun clear() = dao.clear()

    suspend fun restore(events: List<ListeningEvent>) {
        dao.clear()
        events.forEach { event ->
            dao.insert(
                PlayEventEntity(
                    trackKey = event.trackKey,
                    title = event.title,
                    artist = event.artist,
                    isVideo = event.isVideo,
                    playedAt = event.playedAt,
                    listenedMs = event.listenedMs,
                    durationMs = event.durationMs,
                ),
            )
        }
    }
}
