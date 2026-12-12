package com.lumi.player.data.repo

import com.lumi.player.data.db.FavoriteDao
import com.lumi.player.data.db.FavoriteEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FavoritesRepository(private val dao: FavoriteDao) {
    val favoriteKeys: Flow<Set<String>> = dao.observeAll().map { list ->
        list.mapTo(LinkedHashSet(list.size)) { it.trackKey }
    }

    val count: Flow<Int> = dao.observeCount()

    suspend fun toggle(trackKey: String): Boolean {
        val isFavorite = dao.isFavorite(trackKey)
        if (isFavorite) {
            dao.remove(trackKey)
        } else {
            dao.add(FavoriteEntity(trackKey = trackKey, addedAt = System.currentTimeMillis()))
        }
        return !isFavorite
    }

    suspend fun clear() = dao.clear()

    suspend fun restore(keys: List<String>) {
        dao.clear()
        val now = System.currentTimeMillis()
        keys.forEachIndexed { index, key ->
            dao.add(FavoriteEntity(trackKey = key, addedAt = now - index * 1_000L))
        }
    }
}
