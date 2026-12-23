package dev.elogisss.majoscrobbler.ui.charts

/** Distancia en filas desde el final a partir de la que se pide la siguiente página. */
internal const val CHARTS_AUTO_LOAD_DISTANCE = 4

/**
 * Indica si el listado de Charts debe cargar más filas automáticamente al acercarse al final.
 */
internal fun shouldAutoLoadMoreCharts(
    lastVisibleIndex: Int,
    totalItemsCount: Int,
    hasMore: Boolean,
): Boolean = hasMore &&
    totalItemsCount > 0 &&
    lastVisibleIndex >= totalItemsCount - CHARTS_AUTO_LOAD_DISTANCE
