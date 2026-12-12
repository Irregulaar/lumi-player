package com.lumi.player.ui.vm

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lumi.player.LumiApplication
import com.lumi.player.data.db.DownloadEntity
import com.lumi.player.data.model.Track
import com.lumi.player.data.yt.YoutubeEngine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DownloadsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as LumiApplication
    private val context = application.applicationContext
    private val repository = app.container.downloads

    val downloads: StateFlow<List<DownloadEntity>> = repository.downloads.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000L),
        emptyList(),
    )

    val engine = YoutubeEngine.state

    /** Estado de la pausa global de la cola (persistido en ajustes). */
    val paused: StateFlow<Boolean> = app.container.settings.downloadsPaused.state

    init {
        viewModelScope.launch {
            repository.resumeUnfinished()
        }
    }

    fun cancel(id: String) {
        viewModelScope.launch { repository.cancel(id) }
    }

    fun retry(id: String) {
        viewModelScope.launch { repository.retry(id) }
    }

    fun delete(id: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.delete(id)
            onDeleted()
        }
    }

    fun updateEngine() {
        viewModelScope.launch { YoutubeEngine.update(context) }
    }

    fun pauseAll() {
        viewModelScope.launch { repository.pauseAll() }
    }

    fun resumeAll() {
        viewModelScope.launch { repository.resumeAll() }
    }

    fun stopAll() {
        viewModelScope.launch { repository.stopAll() }
    }

    fun retryAllFailed() {
        viewModelScope.launch { repository.retryAllFailed() }
    }

    fun deleteAllFailed(onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteAllFailed()
            onDeleted()
        }
    }

    fun trackFor(entity: DownloadEntity): Track? = repository.toTrack(entity)
}
