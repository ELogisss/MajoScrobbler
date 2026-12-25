package dev.elogisss.majoscrobbler.ui.top

import androidx.navigation.NavType
import androidx.navigation.navArgument
import dev.elogisss.majoscrobbler.viewer.TopHistoryEntity

/** Rutas de los históricos de #1 (`TopHistory`). */
object TopHistoryRoutes {
    const val ROUTE = "top_history?entity={entity}"
    const val ENTITY_ARG = "entity"
    const val DEFAULT_ENTITY = "ARTISTS"

    val arguments = listOf(
        navArgument(ENTITY_ARG) {
            type = NavType.StringType
            defaultValue = DEFAULT_ENTITY
        },
    )

    fun topHistory(entity: TopHistoryEntity): String = "top_history?entity=${entity.name}"
}
