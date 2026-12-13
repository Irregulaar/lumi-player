package com.lumi.player.data.repo

import com.lumi.player.data.db.TrackGainDao
import com.lumi.player.data.db.TrackGainEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Stores per-track loudness measurements and the playback gain derived from them.
 *
 * The analyzer lane writes gains with [putGains]; playback reads [gains] and applies
 * `volume * 10^(gainDb/20)` when volume normalization is enabled.
 */
class LoudnessRepository(private val dao: TrackGainDao) {
    /** trackKey -> gainDb (already clamped to [-12 dB, +10 dB]). */
    val gains: Flow<Map<String, Double>> = dao.observeAll()
        .map { rows -> rows.associate { it.trackKey to it.gainDb } }
        .distinctUntilChanged()

    /**
     * Upserts a batch of measurements.
     *
     * @param entries trackKey -> (loudnessLufs, gainDb). The pair order is
     *   `first = measured loudness`, `second = gain to apply`; both are stored.
     */
    suspend fun putGains(entries: Map<String, Pair<Double, Double>>) {
        if (entries.isEmpty()) return
        val now = System.currentTimeMillis()
        val rows = entries.map { (trackKey, values) ->
            val (lufs, gainDb) = values
            TrackGainEntity(
                trackKey = trackKey,
                gainDb = gainDb,
                loudnessLufs = lufs,
                updatedAt = now,
            )
        }
        dao.putAll(rows)
    }

    /** Removes every stored gain (e.g. after a backup restore or a full rescan). */
    suspend fun clearAll() {
        dao.clear()
    }

    companion object {
        /**
         * Gain that brings [lufs] to [target] loudness, clamped to a sane range
         * so a broken measurement cannot blast or silence a track.
         */
        fun gainFor(lufs: Double, target: Double = -14.0): Double =
            (target - lufs).coerceIn(-12.0, 10.0)
    }
}
