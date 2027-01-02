package dev.elogisss.majoscrobbler.ui.pending

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.data.PendingScrobble
import dev.elogisss.majoscrobbler.backup.PendingHistoryImportOutcome
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Tiempo mínimo que se ve el indicador de actualización. */
private const val REFRESH_FEEDBACK_MS = 900L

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

    private val _discarded = MutableStateFlow<List<PendingScrobble>>(emptyList())

    /** Descartados en esta visita que todavía se pueden recuperar (el último al final). */
    val discarded: StateFlow<List<PendingScrobble>> = _discarded.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    fun discard(item: PendingScrobble) {
        viewModelScope.launch {
            if (container.pendingScrobbleDao.deleteById(item.id) > 0) {
                _discarded.update { it + item }
            }
        }
    }

    /** Devuelve a la cola el último descartado, con su id y estado originales. */
    fun undoDiscard() {
        val item = _discarded.value.lastOrNull() ?: return
        _discarded.update { it.dropLast(1) }
        viewModelScope.launch {
            container.pendingScrobbleDao.insert(item)
            container.syncScheduler.enqueueSync()
        }
    }

    fun clearDiscarded() {
        _discarded.value = emptyList()
    }

    /** Pide enviar la cola ahora; la lista se actualiza sola conforme se envía. */
    fun refresh() {
        if (_refreshing.value) return
        _refreshing.value = true
        viewModelScope.launch {
            container.syncScheduler.enqueueSync()
            delay(REFRESH_FEEDBACK_MS)
            _refreshing.value = false
        }
    }

    suspend fun exportPendingJsonl(): String = container.exportPendingQueue()

    suspend fun importPendingJsonl(text: String): PendingHistoryImportOutcome =
        container.importPendingQueue(text)
}
