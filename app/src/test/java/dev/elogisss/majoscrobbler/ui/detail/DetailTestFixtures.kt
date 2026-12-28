package dev.elogisss.majoscrobbler.ui.detail

import dev.elogisss.majoscrobbler.maloja.Album
import dev.elogisss.majoscrobbler.maloja.AlbumInfo
import dev.elogisss.majoscrobbler.maloja.ArtistInfo
import dev.elogisss.majoscrobbler.maloja.ChartsAlbumsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsArtistsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsTracksResponse
import dev.elogisss.majoscrobbler.maloja.ChartAlbum
import dev.elogisss.majoscrobbler.maloja.ChartTrack
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import dev.elogisss.majoscrobbler.maloja.PerformancePoint
import dev.elogisss.majoscrobbler.maloja.PerformanceResponse
import dev.elogisss.majoscrobbler.maloja.PulsePoint
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.RangeInfo
import dev.elogisss.majoscrobbler.maloja.Scrobble
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.SearchResponse
import dev.elogisss.majoscrobbler.maloja.Track
import dev.elogisss.majoscrobbler.maloja.TrackInfo
import dev.elogisss.majoscrobbler.viewer.CachedValue
import dev.elogisss.majoscrobbler.viewer.ChartQuery
import dev.elogisss.majoscrobbler.viewer.ImageResolution
import dev.elogisss.majoscrobbler.viewer.PerformanceQuery
import dev.elogisss.majoscrobbler.viewer.PulseQuery
import dev.elogisss.majoscrobbler.viewer.ScrobblesQuery
import dev.elogisss.majoscrobbler.viewer.ViewerGateway
import dev.elogisss.majoscrobbler.viewer.ViewerResult

internal const val TEST_SERVER = "https://maloja.ejemplo.com"

internal fun testAlbumsResponse(title: String = "Álbum") = ChartsAlbumsResponse(
    list = listOf(
        ChartAlbum(
            scrobbles = 3,
            album = Album(artists = listOf("Sigur Rós"), albumtitle = title),
            albumId = 5L,
            rank = 1,
        ),
    ),
)

internal fun testTracksResponse(title: String = "Canción") = ChartsTracksResponse(
    list = listOf(
        ChartTrack(
            scrobbles = 3,
            track = Track(artists = listOf("Sigur Rós"), title = title),
            trackId = 9L,
            rank = 1,
        ),
    ),
)

internal fun testPulseResponse(label: String = "Pulse") = PulseResponse(
    list = listOf(PulsePoint(range = RangeInfo(description = label), scrobbles = 4)),
)

internal fun testPerformanceResponse(label: String = "Perf") = PerformanceResponse(
    list = listOf(PerformancePoint(range = RangeInfo(description = label), rank = 1)),
)

internal fun testScrobblesResponse() = ScrobblesResponse(
    list = listOf(Scrobble(time = 1L, track = Track(artists = listOf("Sigur Rós"), title = "Canción"))),
)

internal class FakeDetailExtrasRepository : DetailExtrasRepository {
    val albumQueries = mutableListOf<ChartQuery>()
    val trackQueries = mutableListOf<ChartQuery>()
    val pulseQueries = mutableListOf<PulseQuery>()
    val performanceQueries = mutableListOf<PerformanceQuery>()
    val scrobblesQueries = mutableListOf<ScrobblesQuery>()
    val albumDetailQueries = mutableListOf<Pair<String, String>>()
    val trackDetailQueries = mutableListOf<Pair<List<String>, String>>()
    val artistDetailQueries = mutableListOf<String>()

    var albumsHandler: suspend (ChartQuery) -> ViewerResult<ChartsAlbumsResponse> = {
        ViewerResult.Success(testAlbumsResponse())
    }
    var tracksHandler: suspend (ChartQuery) -> ViewerResult<ChartsTracksResponse> = {
        ViewerResult.Success(testTracksResponse())
    }
    var pulseHandler: suspend (PulseQuery) -> ViewerResult<PulseResponse> = {
        ViewerResult.Success(testPulseResponse())
    }
    var performanceHandler: suspend (PerformanceQuery) -> ViewerResult<PerformanceResponse> = {
        ViewerResult.Success(testPerformanceResponse())
    }
    var scrobblesHandler: suspend (ScrobblesQuery) -> ViewerResult<ScrobblesResponse> = {
        ViewerResult.Success(testScrobblesResponse())
    }
    var albumDetailHandler: suspend (List<String>, String) -> AlbumInfo = { artists, title ->
        AlbumInfo(id = 2L, album = Album(artists = artists, albumtitle = title))
    }
    var trackDetailHandler: suspend (List<String>, String) -> TrackInfo = { artists, title ->
        TrackInfo(id = 3L, track = Track(artists = artists, title = title))
    }
    var artistDetailHandler: suspend (String) -> ArtistInfo = { artist ->
        ArtistInfo(id = 4L, artist = artist)
    }

    override suspend fun chartAlbums(
        query: ChartQuery,
        forceRefresh: Boolean,
        onCached: suspend (CachedValue<ChartsAlbumsResponse>) -> Unit,
    ): ViewerResult<ChartsAlbumsResponse> {
        albumQueries += query
        return albumsHandler(query)
    }

    override suspend fun chartTracks(
        query: ChartQuery,
        forceRefresh: Boolean,
        onCached: suspend (CachedValue<ChartsTracksResponse>) -> Unit,
    ): ViewerResult<ChartsTracksResponse> {
        trackQueries += query
        return tracksHandler(query)
    }

    override suspend fun pulse(
        query: PulseQuery,
        forceRefresh: Boolean,
        onCached: suspend (CachedValue<PulseResponse>) -> Unit,
    ): ViewerResult<PulseResponse> {
        pulseQueries += query
        return pulseHandler(query)
    }

    override suspend fun performance(
        query: PerformanceQuery,
        forceRefresh: Boolean,
        onCached: suspend (CachedValue<PerformanceResponse>) -> Unit,
    ): ViewerResult<PerformanceResponse> {
        performanceQueries += query
        return performanceHandler(query)
    }

    override suspend fun scrobbles(
        query: ScrobblesQuery,
        forceRefresh: Boolean,
        onCached: suspend (CachedValue<ScrobblesResponse>) -> Unit,
    ): ViewerResult<ScrobblesResponse> {
        scrobblesQueries += query
        return scrobblesHandler(query)
    }

    override suspend fun albumDetail(artists: List<String>, title: String): AlbumInfo? {
        albumDetailQueries += artists.joinToString(", ") to title
        return albumDetailHandler(artists, title)
    }

    override suspend fun trackDetail(artists: List<String>, title: String): TrackInfo? {
        trackDetailQueries += artists to title
        return trackDetailHandler(artists, title)
    }

    override suspend fun artistDetail(artist: String): ArtistInfo? {
        artistDetailQueries += artist
        return artistDetailHandler(artist)
    }
}

internal class FakeDetailGateway : ViewerGateway {
    var artistInfoResult: MalojaResult<ArtistInfo> = MalojaResult.Success(
        ArtistInfo(
            id = 1L,
            artist = "Sigur Rós",
            scrobbles = 12,
            position = 1,
            topweeks = 2,
        ),
    )
    var albumInfoResult: MalojaResult<AlbumInfo> = MalojaResult.Success(
        AlbumInfo(id = 2L, album = Album(artists = listOf("Sigur Rós"), albumtitle = "Álbum")),
    )
    var trackInfoResult: MalojaResult<TrackInfo> = MalojaResult.Success(
        TrackInfo(
            id = 3L,
            track = Track(artists = listOf("Sigur Rós"), title = "Canción"),
        ),
    )
    var failFirstImage: Boolean = true
    var imageResolver: (suspend (ImageType, Long) -> ImageResolution)? = null
    var searchResult: MalojaResult<SearchResponse> = MalojaResult.Success(SearchResponse())
    private val imageCalls = mutableMapOf<Pair<ImageType, Long>, Int>()

    override suspend fun search(query: String, max: Int): MalojaResult<SearchResponse> = searchResult

    override suspend fun resolveImage(type: ImageType, id: Long): ImageResolution {
        imageResolver?.let { resolver -> resolver(type, id) }?.let { return it }
        val key = type to id
        val call = (imageCalls[key] ?: 0) + 1
        imageCalls[key] = call
        return if (failFirstImage && call == 1) {
            ImageResolution.Error
        } else {
            ImageResolution.Url(
                url = "$TEST_SERVER/cacheimages/${type.name.lowercase()}-$id",
                fromCache = false,
            )
        }
    }

    override suspend fun artistInfo(artist: String): MalojaResult<ArtistInfo> = artistInfoResult

    override suspend fun trackInfo(
        trackArtists: List<String>,
        title: String,
    ): MalojaResult<TrackInfo> = trackInfoResult

    override suspend fun albumInfo(
        albumArtists: List<String>,
        albumTitle: String,
    ): MalojaResult<AlbumInfo> = albumInfoResult

    override suspend fun pulse(inRange: String?, step: String?): MalojaResult<PulseResponse> =
        MalojaResult.Success(PulseResponse())

    override suspend fun chartArtists(inRange: String?): MalojaResult<ChartsArtistsResponse> =
        MalojaResult.Success(ChartsArtistsResponse())

    override suspend fun chartAlbums(inRange: String?): MalojaResult<ChartsAlbumsResponse> =
        MalojaResult.Success(ChartsAlbumsResponse())

    override suspend fun chartTracks(inRange: String?): MalojaResult<ChartsTracksResponse> =
        MalojaResult.Success(ChartsTracksResponse())

    override suspend fun scrobbles(
        page: Int,
        perpage: Int,
        artist: String?,
        title: String?,
    ): MalojaResult<ScrobblesResponse> = MalojaResult.Success(ScrobblesResponse())
}
