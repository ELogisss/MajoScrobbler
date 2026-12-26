package dev.elogisss.majoscrobbler.viewer

import dev.elogisss.majoscrobbler.maloja.ChartAlbum
import dev.elogisss.majoscrobbler.maloja.ChartArtist
import dev.elogisss.majoscrobbler.maloja.ChartTrack

/** Periodos seleccionables en Charts, con el valor que entiende Maloja. */
enum class ChartPeriod(val apiRange: String) {
    TODAY("today"),
    WEEK("thisweek"),
    MONTH("thismonth"),
    YEAR("thisyear"),
    ALL("alltime"),
}

/** Entidades del chart. */
enum class ChartEntity {
    ARTISTS,
    ALBUMS,
    TRACKS,
}

/** Fila normalizada para la lista de Charts. */
data class ChartRow(
    val rank: Int,
    val title: String,
    val subtitle: String?,
    val scrobbles: Int,
    val entityId: Long?,
    val artists: List<String> = emptyList(),
    val albumArtists: List<String> = emptyList(),
    val albumTitle: String? = null,
)

/** Página calculada en cliente (la API de charts ignora la paginación y devuelve todo). */
data class ClientPage<T>(
    val items: List<T>,
    val pageIndex: Int,
    val pageSize: Int,
    val totalCount: Int,
) {
    val hasMore: Boolean get() = (pageIndex + 1) * pageSize < totalCount
    val totalPages: Int get() = if (totalCount == 0) 0 else (totalCount + pageSize - 1) / pageSize
}

object ClientPagination {
    const val DEFAULT_PAGE_SIZE: Int = 25
    const val HISTORY_PAGE_SIZE: Int = 25

    fun <T> page(items: List<T>, pageIndex: Int, pageSize: Int = DEFAULT_PAGE_SIZE): ClientPage<T> {
        require(pageIndex >= 0) { "pageIndex must be >= 0" }
        require(pageSize > 0) { "pageSize must be > 0" }
        val from = (pageIndex * pageSize).coerceAtMost(items.size)
        val to = ((pageIndex + 1) * pageSize).coerceAtMost(items.size)
        return ClientPage(
            items = items.subList(from, to),
            pageIndex = pageIndex,
            pageSize = pageSize,
            totalCount = items.size,
        )
    }

    fun visibleCount(pageIndex: Int, pageSize: Int = DEFAULT_PAGE_SIZE): Int =
        (pageIndex + 1).coerceAtLeast(1) * pageSize
}

fun ChartArtist.toRow(): ChartRow = ChartRow(
    rank = rank,
    title = artist,
    subtitle = null,
    scrobbles = scrobbles,
    entityId = artistId,
    artists = listOf(artist),
)

fun ChartAlbum.toRow(): ChartRow = ChartRow(
    rank = rank,
    title = album.albumtitle,
    subtitle = album.artists.joinToString(", ").takeIf { it.isNotBlank() },
    scrobbles = scrobbles,
    entityId = albumId,
    artists = album.artists,
    albumArtists = album.artists,
    albumTitle = album.albumtitle,
)

fun ChartTrack.toRow(): ChartRow = ChartRow(
    rank = rank,
    title = track.title,
    subtitle = track.artists.joinToString(", ").takeIf { it.isNotBlank() },
    scrobbles = scrobbles,
    entityId = trackId,
    artists = track.artists,
    albumArtists = track.album?.artists.orEmpty(),
    albumTitle = track.album?.albumtitle,
)
