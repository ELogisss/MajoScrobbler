package dev.elogisss.majoscrobbler.viewer

import dev.elogisss.majoscrobbler.maloja.AlbumInfo
import dev.elogisss.majoscrobbler.maloja.ArtistInfo
import dev.elogisss.majoscrobbler.maloja.ChartsAlbumsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsArtistsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsTracksResponse
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.MalojaClient
import dev.elogisss.majoscrobbler.maloja.MalojaImageResult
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
import dev.elogisss.majoscrobbler.settings.SettingsRepository
import okhttp3.OkHttpClient

/**
 * Gateway de solo lectura del viewer. Desacopla los repositorios de [MalojaClient] para poder
 * sustituirlo por fakes en tests.
 */
interface ViewerGateway {
    suspend fun pulse(inRange: String?, step: String?): MalojaResult<PulseResponse>
    suspend fun chartArtists(inRange: String?): MalojaResult<ChartsArtistsResponse>
    suspend fun chartAlbums(inRange: String?): MalojaResult<ChartsAlbumsResponse>
    suspend fun chartTracks(inRange: String?): MalojaResult<ChartsTracksResponse>
    suspend fun scrobbles(
        page: Int,
        perpage: Int,
        artist: String? = null,
        title: String? = null,
    ): MalojaResult<ScrobblesResponse>
    suspend fun artistInfo(artist: String): MalojaResult<ArtistInfo>
    suspend fun trackInfo(trackArtists: List<String>, title: String): MalojaResult<TrackInfo>
    suspend fun albumInfo(albumArtists: List<String>, albumTitle: String): MalojaResult<AlbumInfo>
    suspend fun resolveImage(type: ImageType, id: Long): ImageResolution

    suspend fun pulse(query: PulseQuery): MalojaResult<PulseResponse> =
        error("pulse(query) no implementado")

    suspend fun performance(query: PerformanceQuery): MalojaResult<PerformanceResponse> =
        error("performance(query) no implementado")

    suspend fun topArtists(query: TopHistoryQuery): MalojaResult<TopArtistsResponse> =
        error("topArtists(query) no implementado")

    suspend fun topTracks(query: TopHistoryQuery): MalojaResult<TopTracksResponse> =
        error("topTracks(query) no implementado")

    suspend fun topAlbums(query: TopHistoryQuery): MalojaResult<TopAlbumsResponse> =
        error("topAlbums(query) no implementado")

    suspend fun search(query: String, max: Int): MalojaResult<SearchResponse> =
        error("search(query, max) no implementado")

    suspend fun scrobbles(query: ScrobblesQuery): MalojaResult<ScrobblesResponse> =
        error("scrobbles(query) no implementado")

    suspend fun numScrobbles(query: ScrobblesQuery): MalojaResult<NumScrobblesResponse> =
        error("numScrobbles(query) no implementado")

    suspend fun chartArtists(query: ChartQuery): MalojaResult<ChartsArtistsResponse> =
        error("chartArtists(query) no implementado")

    suspend fun chartAlbums(query: ChartQuery): MalojaResult<ChartsAlbumsResponse> =
        error("chartAlbums(query) no implementado")

    suspend fun chartTracks(query: ChartQuery): MalojaResult<ChartsTracksResponse> =
        error("chartTracks(query) no implementado")
}

/** Implementación real sobre [MalojaClient]. Las lecturas no llevan API key. */
class MalojaClientGateway(private val client: MalojaClient) : ViewerGateway {
    override suspend fun pulse(inRange: String?, step: String?): MalojaResult<PulseResponse> =
        client.pulse(inRange = inRange, step = step)

    override suspend fun chartArtists(inRange: String?): MalojaResult<ChartsArtistsResponse> =
        client.chartArtists(inRange = inRange)

    override suspend fun chartAlbums(inRange: String?): MalojaResult<ChartsAlbumsResponse> =
        client.chartAlbums(inRange = inRange)

    override suspend fun chartTracks(inRange: String?): MalojaResult<ChartsTracksResponse> =
        client.chartTracks(inRange = inRange)

    override suspend fun scrobbles(
        page: Int,
        perpage: Int,
        artist: String?,
        title: String?,
    ): MalojaResult<ScrobblesResponse> =
        client.scrobbles(page = page, perpage = perpage, artist = artist, title = title)

    override suspend fun artistInfo(artist: String): MalojaResult<ArtistInfo> =
        client.artistInfo(artist)

    override suspend fun trackInfo(
        trackArtists: List<String>,
        title: String,
    ): MalojaResult<TrackInfo> = client.trackInfo(trackArtists = trackArtists, title = title)

    override suspend fun albumInfo(
        albumArtists: List<String>,
        albumTitle: String,
    ): MalojaResult<AlbumInfo> = client.albumInfo(albumArtists = albumArtists, albumTitle = albumTitle)

    override suspend fun pulse(query: PulseQuery): MalojaResult<PulseResponse> {
        val filter = query.filter.toParams(query.associated)
        return client.pulse(
            from = query.from,
            until = query.until,
            inRange = query.inRange,
            artist = filter.artist,
            associated = filter.associated,
            trackArtists = filter.trackArtists,
            title = filter.title,
            albumArtists = filter.albumArtists,
            albumTitle = filter.albumTitle,
            step = query.step,
            stepN = query.stepN,
            trail = query.trail,
            cumulative = query.cumulative,
            page = query.page,
            perpage = query.perpage,
        )
    }

    override suspend fun performance(query: PerformanceQuery): MalojaResult<PerformanceResponse> {
        val filter = query.filter.toParams(query.associated)
        return client.performance(
            from = query.from,
            until = query.until,
            inRange = query.inRange,
            artist = filter.artist,
            associated = filter.associated,
            trackArtists = filter.trackArtists,
            title = filter.title,
            albumArtists = filter.albumArtists,
            albumTitle = filter.albumTitle,
            step = query.step,
            stepN = query.stepN,
            trail = query.trail,
            cumulative = query.cumulative,
            separate = query.separate?.takeIf { it },
        )
    }

    override suspend fun topArtists(query: TopHistoryQuery): MalojaResult<TopArtistsResponse> =
        client.topArtists(
            from = query.from,
            until = query.until,
            inRange = query.inRange,
            step = query.step,
            stepN = query.stepN,
            trail = query.trail,
            cumulative = query.cumulative,
            separate = query.separate?.takeIf { it },
            page = query.page,
            perpage = query.perpage,
        )

    override suspend fun topTracks(query: TopHistoryQuery): MalojaResult<TopTracksResponse> =
        client.topTracks(
            from = query.from,
            until = query.until,
            inRange = query.inRange,
            step = query.step,
            stepN = query.stepN,
            trail = query.trail,
            cumulative = query.cumulative,
            page = query.page,
            perpage = query.perpage,
        )

    override suspend fun topAlbums(query: TopHistoryQuery): MalojaResult<TopAlbumsResponse> =
        client.topAlbums(
            from = query.from,
            until = query.until,
            inRange = query.inRange,
            step = query.step,
            stepN = query.stepN,
            trail = query.trail,
            cumulative = query.cumulative,
            page = query.page,
            perpage = query.perpage,
        )

    override suspend fun search(query: String, max: Int): MalojaResult<SearchResponse> =
        client.search(query = query, max = max)

    override suspend fun scrobbles(query: ScrobblesQuery): MalojaResult<ScrobblesResponse> {
        val filter = query.filter.toParams(query.associated)
        return client.scrobbles(
            page = query.page,
            perpage = query.perpage,
            inRange = query.inRange,
            artist = filter.artist,
            associated = filter.associated,
            trackArtists = filter.trackArtists,
            title = filter.title,
            albumArtists = filter.albumArtists,
            albumTitle = filter.albumTitle,
            reverse = query.reverse,
        )
    }

    override suspend fun numScrobbles(query: ScrobblesQuery): MalojaResult<NumScrobblesResponse> {
        val filter = query.filter.toParams(query.associated)
        return client.numScrobbles(
            inRange = query.inRange,
            artist = filter.artist,
            associated = filter.associated,
            trackArtists = filter.trackArtists,
            title = filter.title,
            albumArtists = filter.albumArtists,
            albumTitle = filter.albumTitle,
        )
    }

    override suspend fun chartArtists(query: ChartQuery): MalojaResult<ChartsArtistsResponse> =
        client.chartArtists(
            inRange = query.inRange,
            // Maloja web solo envía separate=yes al separar colaboraciones; sin el parámetro
            // usa el modo combinado (evita respuestas vacías con separate=no en algunos servers).
            separate = query.separate?.takeIf { it },
        )

    override suspend fun chartAlbums(query: ChartQuery): MalojaResult<ChartsAlbumsResponse> {
        val artistFilter = query.filter as? EntityFilter.Artist
        return client.chartAlbums(
            inRange = query.inRange,
            artist = artistFilter?.name,
            associated = artistFilter?.associated,
        )
    }

    override suspend fun chartTracks(query: ChartQuery): MalojaResult<ChartsTracksResponse> =
        when (val filter = query.filter) {
            is EntityFilter.Artist -> client.chartTracks(
                inRange = query.inRange,
                artist = filter.name,
                associated = filter.associated,
            )
            is EntityFilter.Album -> client.chartTracks(
                inRange = query.inRange,
                albumArtists = filter.artists,
                albumTitle = filter.title,
            )
            null, is EntityFilter.Track -> client.chartTracks(inRange = query.inRange)
        }

    override suspend fun resolveImage(type: ImageType, id: Long): ImageResolution =
        when (val result = client.resolveImage(type = type, id = id)) {
            is MalojaImageResult.Url -> ImageResolution.Url(
                url = result.url,
                fromCache = false,
                external = result.external,
            )

            MalojaImageResult.Placeholder -> ImageResolution.Placeholder
            MalojaImageResult.Error -> ImageResolution.Error
        }
}

/** Crea el gateway del viewer con la URL guardada en ajustes, sin API key. */
class ViewerGatewayProvider(
    private val settingsRepository: SettingsRepository,
    private val okHttpClient: OkHttpClient,
    private val externalImageClient: OkHttpClient? = null,
    private val imageLogger: (code: Int, host: String) -> Unit = { _, _ -> },
) {
    suspend fun currentGateway(): ViewerGateway? {
        val url = settingsRepository.currentServerUrl()
        if (url.isBlank()) return null
        return runCatching {
            MalojaClientGateway(
                MalojaClient(
                    baseUrl = url,
                    apiKey = null,
                    okHttpClient = okHttpClient,
                    externalImageClient = externalImageClient,
                    allowExternalImages = settingsRepository.loadExternalImagesEnabled(),
                    imageLogger = imageLogger,
                ),
            )
        }.getOrNull()
    }
}
