package dev.elogisss.majoscrobbler.ui.insights

import androidx.navigation.NavType
import androidx.navigation.navArgument
import dev.elogisss.majoscrobbler.ui.detail.DetailRoutes
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.ReportStep
import java.net.URLDecoder
import java.net.URLEncoder

/** Argumentos ya codificados para la ruta de una entidad. */
data class EncodedInsightsFilter(
    val entityType: String,
    val artists: String,
    val title: String,
)

/** Rutas de Pulse y Performance (`Insights`). */
object InsightsRoutes {
    const val PULSE = "pulse?step={step}&entityType={entityType}&artists={artists}&title={title}"
    const val PERFORMANCE =
        "performance?step={step}&entityType={entityType}&artists={artists}&title={title}"

    const val STEP_ARG = "step"
    const val ENTITY_TYPE_ARG = "entityType"
    const val ARTISTS_ARG = "artists"
    const val TITLE_ARG = "title"

    val arguments = listOf(
        navArgument(STEP_ARG) {
            type = NavType.StringType
            defaultValue = ""
        },
        navArgument(ENTITY_TYPE_ARG) {
            type = NavType.StringType
            defaultValue = ""
        },
        navArgument(ARTISTS_ARG) {
            type = NavType.StringType
            defaultValue = ""
        },
        navArgument(TITLE_ARG) {
            type = NavType.StringType
            defaultValue = ""
        },
    )

    fun pulse(filter: EntityFilter? = null, step: ReportStep = ReportStep.YEARLY): String =
        buildRoute(base = "pulse", filter = filter, step = step)

    fun performance(filter: EntityFilter, step: ReportStep = ReportStep.WEEKLY): String =
        performanceRoute(filter = filter, step = step)

    /** Construye la ruta de Performance; sin filtro sirve para mostrar su estado sin entidad. */
    fun performanceRoute(filter: EntityFilter? = null, step: ReportStep = ReportStep.WEEKLY): String =
        buildRoute(base = "performance", filter = filter, step = step)

    fun parseStep(step: String?): ReportStep? {
        val value = decode(step.orEmpty()).trim()
        if (value.isEmpty()) return null
        return ReportStep.entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
    }

    fun encodeFilter(filter: EntityFilter?): EncodedInsightsFilter = when (filter) {
        null -> EncodedInsightsFilter(entityType = "", artists = "", title = "")

        is EntityFilter.Artist -> EncodedInsightsFilter(
            entityType = "artist",
            artists = encode(DetailRoutes.formatArtists(listOf(filter.name))),
            title = "",
        )

        is EntityFilter.Track -> EncodedInsightsFilter(
            entityType = "track",
            artists = encode(DetailRoutes.formatArtists(filter.artists)),
            title = encode(filter.title),
        )

        is EntityFilter.Album -> EncodedInsightsFilter(
            entityType = "album",
            artists = encode(DetailRoutes.formatArtists(filter.artists)),
            title = encode(filter.title),
        )
    }

    fun parseFilter(entityType: String?, artists: String?, title: String?): EntityFilter? {
        val type = decode(entityType.orEmpty()).trim().lowercase()
        val artistList = DetailRoutes.parseArtists(decode(artists.orEmpty()))
        val decodedTitle = decode(title.orEmpty())
        return when (type) {
            "artist" -> artistList.firstOrNull()
                ?.takeIf { it.isNotBlank() }
                ?.let { EntityFilter.Artist(it) }

            "track" -> if (artistList.isNotEmpty() && decodedTitle.isNotBlank()) {
                EntityFilter.Track(artists = artistList, title = decodedTitle)
            } else {
                null
            }

            "album" -> if (artistList.isNotEmpty() && decodedTitle.isNotBlank()) {
                EntityFilter.Album(artists = artistList, title = decodedTitle)
            } else {
                null
            }

            else -> null
        }
    }

    private fun buildRoute(base: String, filter: EntityFilter?, step: ReportStep): String {
        val encoded = encodeFilter(filter)
        return "$base?$STEP_ARG=${step.name}" +
            "&$ENTITY_TYPE_ARG=${encoded.entityType}" +
            "&$ARTISTS_ARG=${encoded.artists}" +
            "&$TITLE_ARG=${encoded.title}"
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    /** Acepta tanto valores ya decodificados por NavController como valores percent-encoded. */
    private fun decode(value: String): String =
        runCatching { URLDecoder.decode(value.replace("+", "%2B"), "UTF-8") }
            .getOrDefault(value)
}
