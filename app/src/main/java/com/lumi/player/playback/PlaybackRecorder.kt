package com.lumi.player.playback

import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.lumi.player.data.repo.StatsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Keeps a live play_event row in Room while a track is playing. This means stats
 * survive paused playback and show progress while listening.
 */
class PlaybackRecorder(
    private val player: Player,
    private val repository: StatsRepository,
    private val scope: CoroutineScope,
) : Player.Listener {

    private var eventId: Long? = null
    private var currentKey: String? = null
    private var title: String = ""
    private var artist: String = ""
    private var isVideo: Boolean = false
    private var durationMs: Long = 0L
    private var playedAt: Long = 0L
    private var accumulatedMs: Long = 0L
    private var runningSince: Long = 0L
    private var ticker: Job? = null

    fun start() {
        player.addListener(this)
        prepare(player.currentMediaItem)
        if (player.isPlaying) resume()
    }

    fun finish() {
        pause()
        persist(force = true)
        ticker?.cancel()
        ticker = null
        player.removeListener(this)
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) resume() else pause()
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        if (mediaItem == null) {
            pause()
            persist(force = true)
            return
        }
        if (mediaItem.mediaId == currentKey) return
        pause()
        persist(force = true)
        prepare(mediaItem)
        if (player.isPlaying) resume()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_ENDED) {
            pause()
            persist(force = true)
        }
    }

    private fun prepare(item: MediaItem?) {
        eventId = null
        accumulatedMs = 0L
        runningSince = 0L
        currentKey = null
        title = ""
        artist = ""
        isVideo = false
        durationMs = 0L
        playedAt = 0L
        val track = item?.toTrack() ?: return
        currentKey = track.key
        title = track.displayTitle
        artist = track.displayArtist
        isVideo = track.isVideo
        durationMs = track.durationMs
    }

    private fun resume() {
        if (currentKey == null) prepare(player.currentMediaItem)
        if (currentKey == null) return
        if (eventId == null) {
            playedAt = System.currentTimeMillis()
            val key = currentKey ?: return
            scope.launch {
                eventId = repository.startEvent(
                    trackKey = key,
                    title = title,
                    artist = artist,
                    isVideo = isVideo,
                    durationMs = durationMs,
                    startedAt = playedAt,
                )
                persist(force = true)
            }
        }
        if (runningSince == 0L) {
            runningSince = SystemClock.elapsedRealtime()
        }
        ensureTicker()
    }

    private fun pause() {
        if (runningSince > 0L) {
            accumulatedMs += SystemClock.elapsedRealtime() - runningSince
            runningSince = 0L
        }
        persist(force = true)
    }

    private fun ensureTicker() {
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (isActive) {
                delay(4_000L)
                persist(force = false)
            }
        }
    }

    private fun persist(force: Boolean) {
        val id = eventId ?: return
        if (!force && runningSince == 0L) return
        val active = if (runningSince > 0L) SystemClock.elapsedRealtime() - runningSince else 0L
        val total = (accumulatedMs + active).coerceAtLeast(0L)
        scope.launch {
            repository.updateListened(id, total)
        }
    }
}
