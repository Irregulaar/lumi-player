package com.lumi.player.data.download

import com.yausername.youtubedl_android.YoutubeDL
import java.util.concurrent.ConcurrentHashMap

object DownloadRuntime {
    private val processIds = ConcurrentHashMap<String, String>()

    fun register(downloadId: String, processId: String) {
        processIds[downloadId] = processId
    }

    fun unregister(downloadId: String) {
        processIds.remove(downloadId)
    }

    fun cancel(downloadId: String): Boolean {
        val processId = processIds[downloadId] ?: return false
        return runCatching {
            YoutubeDL.getInstance().destroyProcessById(processId)
        }.getOrDefault(false)
    }
}
