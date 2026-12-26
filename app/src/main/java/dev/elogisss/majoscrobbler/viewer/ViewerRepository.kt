package dev.elogisss.majoscrobbler.viewer

import dev.elogisss.majoscrobbler.maloja.AlbumInfo
import dev.elogisss.majoscrobbler.maloja.ArtistInfo
import dev.elogisss.majoscrobbler.maloja.ChartsAlbumsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsArtistsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsTracksResponse
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.MalojaApiError
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import dev.elogisss.majoscrobbler.maloja.NumScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.PerformanceResponse
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.SearchResponse
import dev.elogisss.majoscrobbler.maloja.TopAlbumsResponse
import dev.elogisss.majoscrobbler.maloja.TopArtistsResponse
import dev.elogisss.majoscrobbler.maloja.TopTracksResponse
import dev.elogisss.majoscrobbler.maloja.TrackInfo
import java.net.URLEncoder
import kotlinx.serialization.KSerializer

/** Errores tipados del viewer. */
sealed interface ViewerError {
    data class Api(val error: MalojaApiError) : ViewerError
    data object Network : ViewerError
    data object NotConfigured : ViewerError

    /** HTTP 401: el proxy o la auth del servidor piden credenciales. */
    data object ProxyAuthRequired : ViewerError

    /** HTTP 403: Maloja rechazó la API key. */
    data object ApiKeyRejected : ViewerError

    /** La caché se invalidó repetidamente mientras llegaba la respuesta; hay que reintentar. */
    data object Stale : ViewerError
}

/** Resultado de una lectura del viewer con su origen (red o caché). */
sealed interface ViewerResult<out T> {
    data class Success<T>(
        val data: T,
        val fromCache: Boolean = false,
        val offline: Boolean = false,
        val fetchedAt: Long = 0L,
    ) : ViewerResult<T>

    data class Failure<T>(
        val error: ViewerError,
        val cachedData: T? = null,
        val cachedFetchedAt: Long? = null,
    ) : ViewerResult<T>
}

object ViewerCacheKeys {
    fun pulse(query: PulseQuery): String = QueryKeyBuilder("pulse").apply {
        appendTimeRange(query.from, query.until, query.inRange)
        appendStep(query.step, query.stepN, query.trail, query.cumulative)
        appendFilter(query.filter, query.associated)
        param("separate", query.separate?.asFlag())
        param("page", query.page?.toString())
        param("perpage", query.perpage?.toString())
    }.toString()

    fun performance(query: PerformanceQuery): String = QueryKeyBuilder("performance").apply {
        appendTimeRange(query.from, query.until, query.inRange)
        appendStep(query.step, query.stepN, query.trail, query.cumulative)
        appendFilter(query.filter, query.associated)
        param("separate", query.separate?.asFlag())
    }.toString()

    fun top(entity: TopHistoryEntity, query: TopHistoryQuery): String =
        QueryKeyBuilder("top/${entity.name.lowercase()}").apply {
            appendTimeRange(query.from, query.until, query.inRange)
            appendStep(query.step, query.stepN, query.trail, query.cumulative)
            param("separate", query.separate?.asFlag())
            param("page", query.page.toString())
            param("perpage", query.perpage.toString())
        }.toString()

    fun search(query: String, max: Int): String = QueryKeyBuilder("search").apply {
        param("query", encode(query))
        param("max", max.toString())
    }.toString()

    fun scrobbles(query: ScrobblesQuery): String = QueryKeyBuilder("scrobbles").apply {
        param("page", query.page.toString())
        param("perpage", query.perpage.toString())
        param("in", query.inRange)
        appendFilter(query.filter, query.associated)
        param("reverse", query.reverse?.asFlag())
    }.toString()

    fun numScrobbles(query: ScrobblesQuery): String = QueryKeyBuilder("numscrobbles").apply {
        param("page", query.page.toString())
        param("perpage", query.perpage.toString())
        param("in", query.inRange)
        appendFilter(query.filter, query.associated)
        param("reverse", query.reverse?.asFlag())
    }.toString()

    fun chartArtists(query: ChartQuery): String = chartKey("charts/artists", query)

    fun chartAlbums(query: ChartQuery): String = chartKey("charts/albums", query)

    fun chartTracks(query: ChartQuery): String = chartKey("charts/tracks", query)

    private fun chartKey(base: String, query: ChartQuery): String =
        QueryKeyBuilder(base).apply {
            param("in", query.inRange)
            param("separate", query.separate?.asFlag())
            appendFilter(query.filter, fallbackAssociated = null)
        }.toString()

    fun pulse(inRange: String, step: String): String = "pulse?in=$inRange&step=$step"
    fun chartArtists(inRange: String): String = "charts/artists?in=$inRange"
    fun chartAlbums(inRange: String): String = "charts/albums?in=$inRange"
    fun chartTracks(inRange: String): String = "charts/tracks?in=$inRange"
    fun scrobbles(
        page: Int,
        perpage: Int,
        artist: String? = null,
        title: String? = null,
    ): String = buildString {
        append("scrobbles?page=").append(page).append("&perpage=").append(perpage)
        if (!artist.isNullOrBlank()) append("&artist=").append(encode(artist))
        if (!title.isNullOrBlank()) append("&title=").append(encode(title))
    }

    fun artistInfo(artist: String): String = "artistinfo?artist=${encode(artist)}"

    fun trackInfo(artists: List<String>, title: String): String =
        "trackinfo?trackartist=${encodeArtists(artists)}&title=${encode(title)}"

    fun albumInfo(artists: List<String>, title: String): String =
        "albuminfo?albumartist=${encodeArtists(artists)}&albumtitle=${encode(title)}"

    fun image(baseUrl: String, type: ImageType, id: Long): String =
        "image?server=${encode(baseUrl)}&${type.queryName}=$id"

    private fun encodeArtists(artists: List<String>): String =
        artists.joinToString(",") { encode(it) }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun Boolean.asFlag(): String = if (this) "yes" else "no"

    private class QueryKeyBuilder(base: String) {
        private val builder = StringBuilder(base)
        private var hasParams = false

        fun param(name: String, value: String?) {
            if (value == null) return
            builder.append(if (hasParams) '&' else '?').append(name).append('=').append(value)
            hasParams = true
        }

        fun appendTimeRange(from: String?, until: String?, inRange: String?) {
            param("from", from)
            param("until", until)
            param("in", inRange)
        }

        fun appendStep(step: String?, stepN: Int?, trail: Int?, cumulative: Boolean?) {
            param("step", step)
            param("stepn", stepN?.toString())
            param("trail", trail?.toString())
            param("cumulative", cumulative?.asFlag())
        }

        fun appendFilter(filter: EntityFilter?, fallbackAssociated: Boolean?) {
            val params = filter.toParams(fallbackAssociated)
            param("artist", params.artist?.let(::encode))
            param("associated", params.associated?.asFlag())
            if (params.trackArtists.isNotEmpty()) {
                param("trackartist", encodeArtists(params.trackArtists))
            }
            param("title", params.title?.let(::encode))
            if (params.albumArtists.isNotEmpty()) {
                param("albumartist", encodeArtists(params.albumArtists))
            }
            param("albumtitle", params.albumTitle?.let(::encode))
        }

        override fun toString(): String = builder.toString()
    }
}

/**
 * Repositorio de lecturas del viewer con caché primero y caída a caché sin red.
 *
 * Flujo de [load]:
 * 1. Si hay caché, se entrega a `onCached` para pintar algo inmediatamente.
 * 2. Si la caché está fresca y no se fuerza refresco, se devuelve sin red.
 * 3. Se consulta el gateway; éxito guarda en caché, error de red devuelve la última caché
 *    (aunque esté caducada) con `offline = true`, y error de API devuelve [ViewerError.Api].
 */
class ViewerRepository(
    private val cache: ViewerCache,
    private val gatewayProvider: suspend () -> ViewerGateway?,
) {
    suspend fun clearCache() {
        cache.clear()
    }

    suspend fun <T> load(
        key: String,
        kind: CacheKind,
        serializer: KSerializer<T>,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<T>) -> Unit = {},
        fetch: suspend (ViewerGateway) -> MalojaResult<T>,
    ): ViewerResult<T> = loadAttempt(
        key = key,
        kind = kind,
        serializer = serializer,
        forceRefresh = forceRefresh,
        onCached = onCached,
        fetch = fetch,
        retriesLeft = 1,
    )

    private suspend fun <T> loadAttempt(
        key: String,
        kind: CacheKind,
        serializer: KSerializer<T>,
        forceRefresh: Boolean,
        onCached: suspend (CachedValue<T>) -> Unit,
        fetch: suspend (ViewerGateway) -> MalojaResult<T>,
        retriesLeft: Int,
    ): ViewerResult<T> {
        val generation = cache.currentGeneration()
        val cached = cache.get(key, serializer)
        if (cached != null) onCached(cached)
        if (cached != null && cached.fresh && !forceRefresh) {
            return ViewerResult.Success(
                data = cached.data,
                fromCache = true,
                offline = false,
                fetchedAt = cached.fetchedAt,
            )
        }

        val gateway = gatewayProvider()
        if (gateway == null) {
            return ViewerResult.Failure(
                error = ViewerError.NotConfigured,
                cachedData = cached?.data,
                cachedFetchedAt = cached?.fetchedAt,
            )
        }

        return when (val result = fetch(gateway)) {
            is MalojaResult.Success -> {
                val fetchedAt = cache.putIfGeneration(
                    key = key,
                    kind = kind,
                    serializer = serializer,
                    value = result.value,
                    expectedGeneration = generation,
                )
                if (fetchedAt == null) {
                    if (retriesLeft > 0) {
                        return loadAttempt(
                            key = key,
                            kind = kind,
                            serializer = serializer,
                            forceRefresh = forceRefresh,
                            onCached = onCached,
                            fetch = fetch,
                            retriesLeft = retriesLeft - 1,
                        )
                    }
                    return ViewerResult.Failure(ViewerError.Stale)
                }
                ViewerResult.Success(
                    data = result.value,
                    fromCache = false,
                    offline = false,
                    fetchedAt = fetchedAt,
                )
            }

            is MalojaResult.NetworkError -> {
                if (cached != null) {
                    ViewerResult.Success(
                        data = cached.data,
                        fromCache = true,
                        offline = true,
                        fetchedAt = cached.fetchedAt,
                    )
                } else {
                    ViewerResult.Failure(ViewerError.Network)
                }
            }

            is MalojaResult.ApiError -> ViewerResult.Failure(
                error = when (result.error.statusCode) {
                    401 -> ViewerError.ProxyAuthRequired
                    403 -> ViewerError.ApiKeyRejected
                    else -> ViewerError.Api(result.error)
                },
                cachedData = cached?.data,
                cachedFetchedAt = cached?.fetchedAt,
            )
        }
    }

    suspend fun pulse(
        inRange: String = HOME_PULSE_RANGE,
        step: String = HOME_PULSE_STEP,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<PulseResponse>) -> Unit = {},
    ): ViewerResult<PulseResponse> = load(
        key = ViewerCacheKeys.pulse(inRange, step),
        kind = CacheKind.HOME_PULSE,
        serializer = PulseResponse.serializer(),
        forceRefresh = forceRefresh,
        onCached = onCached,
    ) { gateway -> gateway.pulse(inRange, step) }

    suspend fun homeTopArtists(
        inRange: String = HOME_TOP_RANGE,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<ChartsArtistsResponse>) -> Unit = {},
    ): ViewerResult<ChartsArtistsResponse> = load(
        key = ViewerCacheKeys.chartArtists(inRange),
        kind = CacheKind.HOME_TOP,
        serializer = ChartsArtistsResponse.serializer(),
        forceRefresh = forceRefresh,
        onCached = onCached,
    ) { gateway -> gateway.chartArtists(inRange) }

    suspend fun chartArtists(
        inRange: String,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<ChartsArtistsResponse>) -> Unit = {},
    ): ViewerResult<ChartsArtistsResponse> = load(
        key = ViewerCacheKeys.chartArtists(inRange),
        kind = CacheKind.CHARTS,
        serializer = ChartsArtistsResponse.serializer(),
        forceRefresh = forceRefresh,
        onCached = onCached,
    ) { gateway -> gateway.chartArtists(inRange) }

    suspend fun chartAlbums(
        inRange: String,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<ChartsAlbumsResponse>) -> Unit = {},
    ): ViewerResult<ChartsAlbumsResponse> = load(
        key = ViewerCacheKeys.chartAlbums(inRange),
        kind = CacheKind.CHARTS,
        serializer = ChartsAlbumsResponse.serializer(),
        forceRefresh = forceRefresh,
        onCached = onCached,
    ) { gateway -> gateway.chartAlbums(inRange) }

    suspend fun chartTracks(
        inRange: String,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<ChartsTracksResponse>) -> Unit = {},
    ): ViewerResult<ChartsTracksResponse> = load(
        key = ViewerCacheKeys.chartTracks(inRange),
        kind = CacheKind.CHARTS,
        serializer = ChartsTracksResponse.serializer(),
        forceRefresh = forceRefresh,
        onCached = onCached,
    ) { gateway -> gateway.chartTracks(inRange) }

    suspend fun homeScrobbles(
        perpage: Int = HOME_SCROBBLES_LIMIT,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<ScrobblesResponse>) -> Unit = {},
    ): ViewerResult<ScrobblesResponse> = load(
        key = ViewerCacheKeys.scrobbles(page = 0, perpage = perpage),
        kind = CacheKind.HOME_SCROBBLES,
        serializer = ScrobblesResponse.serializer(),
        forceRefresh = forceRefresh,
        onCached = onCached,
    ) { gateway -> gateway.scrobbles(page = 0, perpage = perpage) }

    suspend fun historyPage(
        page: Int,
        perpage: Int = HISTORY_PAGE_SIZE,
        artist: String? = null,
        title: String? = null,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<ScrobblesResponse>) -> Unit = {},
    ): ViewerResult<ScrobblesResponse> = load(
        key = ViewerCacheKeys.scrobbles(page, perpage, artist, title),
        kind = CacheKind.HISTORY,
        serializer = ScrobblesResponse.serializer(),
        forceRefresh = forceRefresh,
        onCached = onCached,
    ) { gateway -> gateway.scrobbles(page = page, perpage = perpage, artist = artist, title = title) }

    suspend fun artistDetail(
        artist: String,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<ArtistInfo>) -> Unit = {},
    ): ViewerResult<ArtistInfo> = load(
        key = ViewerCacheKeys.artistInfo(artist),
        kind = CacheKind.DETAIL,
        serializer = ArtistInfo.serializer(),
        forceRefresh = forceRefresh,
        onCached = onCached,
    ) { gateway -> gateway.artistInfo(artist) }

    suspend fun trackDetail(
        artists: List<String>,
        title: String,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<TrackInfo>) -> Unit = {},
    ): ViewerResult<TrackInfo> = load(
        key = ViewerCacheKeys.trackInfo(artists, title),
        kind = CacheKind.DETAIL,
        serializer = TrackInfo.serializer(),
        forceRefresh = forceRefresh,
        onCached = onCached,
    ) { gateway -> gateway.trackInfo(artists, title) }

    suspend fun albumDetail(
        artists: List<String>,
        title: String,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<AlbumInfo>) -> Unit = {},
    ): ViewerResult<AlbumInfo> = load(
        key = ViewerCacheKeys.albumInfo(artists, title),
        kind = CacheKind.DETAIL,
        serializer = AlbumInfo.serializer(),
        forceRefresh = forceRefresh,
        onCached = onCached,
    ) { gateway -> gateway.albumInfo(artists, title) }

    suspend fun pulse(
        query: PulseQuery,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<PulseResponse>) -> Unit = {},
    ): ViewerResult<PulseResponse> = load(
        key = ViewerCacheKeys.pulse(query),
        kind = CacheKind.INSIGHTS,
        serializer = PulseResponse.serializer(),
        forceRefresh = forceRefresh,
        onCached = onCached,
    ) { gateway -> gateway.pulse(query) }

    suspend fun performance(
        query: PerformanceQuery,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<PerformanceResponse>) -> Unit = {},
    ): ViewerResult<PerformanceResponse> = load(
        key = ViewerCacheKeys.performance(query),
        kind = CacheKind.INSIGHTS,
        serializer = PerformanceResponse.serializer(),
        forceRefresh = forceRefresh,
        onCached = onCached,
    ) { gateway -> gateway.performance(query) }

    suspend fun topArtists(
        query: TopHistoryQuery,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<TopArtistsResponse>) -> Unit = {},
    ): ViewerResult<TopArtistsResponse> = load(
        key = ViewerCacheKeys.top(TopHistoryEntity.ARTISTS, query),
        kind = CacheKind.TOP_HISTORY,
        serializer = TopArtistsResponse.serializer(),
        forceRefresh = forceRefresh,
        onCached = onCached,
    ) { gateway -> gateway.topArtists(query) }

    suspend fun topTracks(
        query: TopHistoryQuery,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<TopTracksResponse>) -> Unit = {},
    ): ViewerResult<TopTracksResponse> = load(
        key = ViewerCacheKeys.top(TopHistoryEntity.TRACKS, query),
        kind = CacheKind.TOP_HISTORY,
        serializer = TopTracksResponse.serializer(),
        forceRefresh = forceRefresh,
        onCached = onCached,
    ) { gateway -> gateway.topTracks(query) }

    suspend fun topAlbums(
        query: TopHistoryQuery,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<TopAlbumsResponse>) -> Unit = {},
    ): ViewerResult<TopAlbumsResponse> = load(
        key = ViewerCacheKeys.top(TopHistoryEntity.ALBUMS, query),
        kind = CacheKind.TOP_HISTORY,
        serializer = TopAlbumsResponse.serializer(),
        forceRefresh = forceRefresh,
        onCached = onCached,
    ) { gateway -> gateway.topAlbums(query) }

    suspend fun search(
        query: String,
        max: Int = 5,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<SearchResponse>) -> Unit = {},
    ): ViewerResult<SearchResponse> = load(
        key = ViewerCacheKeys.search(query, max),
        kind = CacheKind.SEARCH,
        serializer = SearchResponse.serializer(),
        forceRefresh = forceRefresh,
        onCached = onCached,
    ) { gateway -> gateway.search(query, max) }

    suspend fun scrobbles(
        query: ScrobblesQuery,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<ScrobblesResponse>) -> Unit = {},
    ): ViewerResult<ScrobblesResponse> = load(
        key = ViewerCacheKeys.scrobbles(query),
        kind = CacheKind.HISTORY,
        serializer = ScrobblesResponse.serializer(),
        forceRefresh = forceRefresh,
        onCached = onCached,
    ) { gateway -> gateway.scrobbles(query) }

    suspend fun numScrobbles(
        query: ScrobblesQuery,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<NumScrobblesResponse>) -> Unit = {},
    ): ViewerResult<NumScrobblesResponse> = load(
        key = ViewerCacheKeys.numScrobbles(query),
        kind = CacheKind.SCROBBLES_COUNT,
        serializer = NumScrobblesResponse.serializer(),
        forceRefresh = forceRefresh,
        onCached = onCached,
    ) { gateway -> gateway.numScrobbles(query) }

    suspend fun chartArtists(
        query: ChartQuery,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<ChartsArtistsResponse>) -> Unit = {},
    ): ViewerResult<ChartsArtistsResponse> = load(
        key = ViewerCacheKeys.chartArtists(query),
        kind = CacheKind.CHARTS,
        serializer = ChartsArtistsResponse.serializer(),
        forceRefresh = forceRefresh,
        onCached = onCached,
    ) { gateway -> gateway.chartArtists(query) }

    suspend fun chartAlbums(
        query: ChartQuery,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<ChartsAlbumsResponse>) -> Unit = {},
    ): ViewerResult<ChartsAlbumsResponse> = load(
        key = ViewerCacheKeys.chartAlbums(query),
        kind = CacheKind.CHARTS,
        serializer = ChartsAlbumsResponse.serializer(),
        forceRefresh = forceRefresh,
        onCached = onCached,
    ) { gateway -> gateway.chartAlbums(query) }

    suspend fun chartTracks(
        query: ChartQuery,
        forceRefresh: Boolean = false,
        onCached: suspend (CachedValue<ChartsTracksResponse>) -> Unit = {},
    ): ViewerResult<ChartsTracksResponse> = load(
        key = ViewerCacheKeys.chartTracks(query),
        kind = CacheKind.CHARTS,
        serializer = ChartsTracksResponse.serializer(),
        forceRefresh = forceRefresh,
        onCached = onCached,
    ) { gateway -> gateway.chartTracks(query) }

    companion object {
        const val HOME_PULSE_RANGE = "thisyear"
        const val HOME_PULSE_STEP = "month"
        const val HOME_TOP_RANGE = "thisweek"
        const val HOME_SCROBBLES_LIMIT = 12
        const val HISTORY_PAGE_SIZE = 25
    }
}
