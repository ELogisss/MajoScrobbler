package dev.elogisss.majoscrobbler.ui.detail

import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.maloja.ChartAlbum
import dev.elogisss.majoscrobbler.maloja.PerformancePoint
import dev.elogisss.majoscrobbler.maloja.PulsePoint
import dev.elogisss.majoscrobbler.ui.home.HomePulsePeriod
import dev.elogisss.majoscrobbler.ui.insights.InsightsRow
import dev.elogisss.majoscrobbler.ui.insights.performanceRows
import dev.elogisss.majoscrobbler.viewer.ChartEntity
import dev.elogisss.majoscrobbler.viewer.ChartPeriod
import dev.elogisss.majoscrobbler.viewer.ChartQuery
import dev.elogisss.majoscrobbler.viewer.ChartsFilterRequest
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.HistoryFilterRequest
import dev.elogisss.majoscrobbler.viewer.HistoryRange
import dev.elogisss.majoscrobbler.viewer.PerformanceQuery
import dev.elogisss.majoscrobbler.viewer.PulseQuery
import dev.elogisss.majoscrobbler.viewer.ReportStep
import dev.elogisss.majoscrobbler.viewer.ScrobblesQuery
import dev.elogisss.majoscrobbler.viewer.trailingSince
import java.time.LocalDate

/** Periodos de 12 unidades para los widgets de Pulse y Performance en las fichas. */
enum class DetailInsightsPeriod(
    val step: ReportStep,
    val labelRes: Int,
) {
    DAY(ReportStep.DAILY, R.string.detail_period_day),
    WEEK(ReportStep.WEEKLY, R.string.detail_period_week),
    MONTH(ReportStep.MONTHLY, R.string.detail_period_month),
    YEAR(ReportStep.YEARLY, R.string.detail_period_year),
}

/** Equivalencia con el selector compacto de Pulse de Inicio. */
fun DetailInsightsPeriod.toHomePulsePeriod(): HomePulsePeriod = when (this) {
    DetailInsightsPeriod.DAY -> HomePulsePeriod.DAY
    DetailInsightsPeriod.WEEK -> HomePulsePeriod.WEEK
    DetailInsightsPeriod.MONTH -> HomePulsePeriod.MONTH
    DetailInsightsPeriod.YEAR -> HomePulsePeriod.YEAR
}

fun HomePulsePeriod.toDetailInsightsPeriod(): DetailInsightsPeriod = when (this) {
    HomePulsePeriod.DAY -> DetailInsightsPeriod.DAY
    HomePulsePeriod.WEEK -> DetailInsightsPeriod.WEEK
    HomePulsePeriod.MONTH -> DetailInsightsPeriod.MONTH
    HomePulsePeriod.YEAR -> DetailInsightsPeriod.YEAR
}

/** Consultas tipadas de todas las secciones extra de una ficha. */
data class DetailExtrasQueries(
    val topAlbums: ChartQuery?,
    val topTracks: ChartQuery?,
    val pulse: PulseQuery,
    val performance: PerformanceQuery,
    val lastScrobbles: ScrobblesQuery,
)

/**
 * Construye las consultas de las secciones extra de detalle.
 *
 * Los álbumes solo se piden para artistas y las canciones para artistas o álbumes; una canción no
 * carga ninguna de las dos listas. Los widgets de Insights comparten el mismo `from` de 12
 * periodos y el filtro de la ficha.
 */
fun detailExtrasQueries(
    isArtist: Boolean,
    filter: EntityFilter,
    period: DetailInsightsPeriod,
    today: LocalDate,
): DetailExtrasQueries {
    val from = trailingSince(period.step, today, 12)
    val step = period.step.apiStep
    val topAlbums = if (isArtist && filter is EntityFilter.Artist) {
        ChartQuery(inRange = "alltime", filter = filter)
    } else {
        null
    }
    val topTracks = if (filter is EntityFilter.Artist || filter is EntityFilter.Album) {
        ChartQuery(inRange = "alltime", filter = filter)
    } else {
        null
    }
    return DetailExtrasQueries(
        topAlbums = topAlbums,
        topTracks = topTracks,
        pulse = PulseQuery(
            from = from,
            step = step,
            trail = 1,
            filter = filter,
            associated = null,
            separate = null,
        ),
        performance = PerformanceQuery(
            from = from,
            step = step,
            trail = 1,
            filter = filter,
            associated = null,
            separate = null,
        ),
        lastScrobbles = ScrobblesQuery(page = 0, perpage = 16, filter = filter),
    )
}

private val albumTitleWhitespace = Regex("\\s+")

/**
 * Colapsa álbumes repetidos del chart de un artista (Maloja devuelve una entrada por variante
 * de artistas, p. ej. «Shine» de Estelle y «Shine» de Kanye West, Estelle). Conserva la primera
 * aparición (la de más scrobbles) y no toca títulos distintos.
 */
internal fun distinctArtistAlbums(albums: List<ChartAlbum>): List<ChartAlbum> {
    val seenTitles = HashSet<String>()
    val seenIds = HashSet<Long>()
    return albums.filter { row ->
        val normalizedTitle = row.album.albumtitle
            .trim()
            .replace(albumTitleWhitespace, " ")
            .lowercase()
        val id = row.albumId?.takeIf { it > 0L }
        val duplicateTitle = normalizedTitle.isNotEmpty() && !seenTitles.add(normalizedTitle)
        val duplicateId = id != null && !seenIds.add(id)
        !duplicateTitle && !duplicateId
    }
}

/** Últimos [limit] puntos de Pulse en su orden original para el widget de la ficha. */
fun latestWidgetPoints(points: List<PulsePoint>, limit: Int = 12): List<PulsePoint> =
    points.takeLast(limit)

/** Filas de Performance de los últimos 12 periodos con la fórmula compartida de Insights. */
fun performanceWidgetRows(points: List<PerformancePoint>): List<InsightsRow> =
    performanceRows(points.takeLast(12))

/** Petición de Charts filtrado para la lista completa de álbumes de un artista. */
fun detailAlbumsChartsRequest(filter: EntityFilter): ChartsFilterRequest =
    ChartsFilterRequest(
        entity = ChartEntity.ALBUMS,
        filter = filter,
        period = ChartPeriod.ALL,
    )

/** Petición de Charts filtrado para la lista completa de Top Tracks de artista o álbum. */
fun detailTopTracksChartsRequest(filter: EntityFilter): ChartsFilterRequest =
    ChartsFilterRequest(
        entity = ChartEntity.TRACKS,
        filter = filter,
        period = ChartPeriod.ALL,
    )

/** Petición de Charts de posición/top de una ficha: siempre todo el tiempo. */
fun detailChartsRequest(entity: ChartEntity): ChartsFilterRequest =
    ChartsFilterRequest(entity = entity, period = ChartPeriod.ALL)

/**
 * Petición de Historial filtrado para las cifras y scrobbles recientes de una ficha.
 *
 * Fija `range = allTime()` para abrir todo el historial de la entidad, como la web, en lugar de
 * heredar el último periodo que tuviera seleccionado el Historial.
 */
fun detailHistoryFilterRequest(filter: EntityFilter): HistoryFilterRequest =
    HistoryFilterRequest(range = HistoryRange.allTime(), filter = filter)
