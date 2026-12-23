package dev.elogisss.majoscrobbler.ui.pending

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.data.PendingScrobble
import dev.elogisss.majoscrobbler.backup.PendingHistoryImportOutcome
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PendingViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as MajoScrobblerApp).container

    val queue: StateFlow<List<PendingScrobble>> =
        container.pendingScrobbleDao.observeQueue()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun retryFailed() {
        viewModelScope.launch {
            container.pendingScrobbleDao.resetFailedToPending()
            container.syncScheduler.enqueueSync()
        }
    }

    fun discard(id: Long) {
        viewModelScope.launch {
            container.pendingScrobbleDao.deleteById(id)
        }
    }

    suspend fun exportPendingJsonl(): String = container.exportPendingQueue()

    suspend fun importPendingJsonl(text: String): PendingHistoryImportOutcome =
        container.importPendingQueue(text)
}
