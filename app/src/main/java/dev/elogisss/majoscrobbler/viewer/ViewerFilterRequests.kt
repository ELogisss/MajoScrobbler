package dev.elogisss.majoscrobbler.viewer

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Petición de filtro para la pantalla de Charts (entidad y filtro de entidad). */
data class ChartsFilterRequest(
    val entity: ChartEntity,
    val filter: EntityFilter? = null,
)

/** Petición de filtro para la pantalla de historial (rango, filtro y artistas asociados). */
data class HistoryFilterRequest(
    val range: HistoryRange? = null,
    val filter: EntityFilter? = null,
    val associated: Boolean? = null,
)

/**
 * Bus de peticiones de filtro entre pantallas.
 *
 * Una pantalla deja una petición con `request*` y la pantalla destino la recoge y limpia con
 * `consume*`, de forma que una petición se aplica una sola vez.
 */
class ViewerFilterRequests {
    private val mutableCharts = MutableStateFlow<ChartsFilterRequest?>(null)
    val charts: StateFlow<ChartsFilterRequest?> = mutableCharts.asStateFlow()
    val chartsRequests: StateFlow<ChartsFilterRequest?> get() = charts

    private val mutableHistory = MutableStateFlow<HistoryFilterRequest?>(null)
    val history: StateFlow<HistoryFilterRequest?> = mutableHistory.asStateFlow()
    val historyRequests: StateFlow<HistoryFilterRequest?> get() = history

    fun requestCharts(request: ChartsFilterRequest) {
        mutableCharts.value = request
    }

    fun consumeCharts(): ChartsFilterRequest? = consume(mutableCharts)

    fun requestHistory(request: HistoryFilterRequest) {
        mutableHistory.value = request
    }

    fun consumeHistory(): HistoryFilterRequest? = consume(mutableHistory)

    private fun <T> consume(flow: MutableStateFlow<T?>): T? {
        while (true) {
            val current = flow.value ?: return null
            if (flow.compareAndSet(current, null)) return current
        }
    }
}
