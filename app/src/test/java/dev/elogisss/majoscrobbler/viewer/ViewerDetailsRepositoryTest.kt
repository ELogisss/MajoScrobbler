package dev.elogisss.majoscrobbler.viewer

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.data.MajoScrobblerDatabase
import dev.elogisss.majoscrobbler.maloja.Album
import dev.elogisss.majoscrobbler.maloja.AlbumInfo
import dev.elogisss.majoscrobbler.maloja.ArtistInfo
import dev.elogisss.majoscrobbler.maloja.ChartsAlbumsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsArtistsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsTracksResponse
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.MalojaApiError
import dev.elogisss.majoscrobbler.maloja.MalojaImages
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.Track
import dev.elogisss.majoscrobbler.maloja.TrackInfo
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ViewerDetailsRepositoryTest {
    private lateinit var database: MajoScrobblerDatabase
    private lateinit var cache: ViewerCache
    private lateinit var gateway: FakeDetailGateway
    private var now: Long = 1_700_000_000_000L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MajoScrobblerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        cache = ViewerCache(database.cachedResponseDao(), clock = { now })
        gateway = FakeDetailGateway()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun repository(provider: suspend () -> ViewerGateway? = { gateway }) =
        ViewerRepository(cache, provider)

    @Test
    fun artistDetailSuccessCachesAndFreshCacheSkipsGateway() = runTest {
        val info = ArtistInfo(artist = "Artist", scrobbles = 12, position = 3, id = 688L, topweeks = 2)
        gateway.artistResult = MalojaResult.Success(info)
        val repo = repository()

        val first = repo.artistDetail("Artist")
        assertTrue(first is ViewerResult.Success)
        val firstSuccess = first as ViewerResult.Success
        assertEquals(info, firstSuccess.data)
        assertEquals(1, gateway.artistCalls)

        val second = repo.artistDetail("Artist")
        assertTrue(second is ViewerResult.Success)
        val secondSuccess = second as ViewerResult.Success
        assertEquals(info, secondSuccess.data)
        assertTrue(secondSuccess.fromCache)
        assertEquals(1, gateway.artistCalls)

        val cached = cache.get(ViewerCacheKeys.artistInfo("Artist"), ArtistInfo.serializer())
        assertEquals(info, cached!!.data)
        assertEquals(CacheKind.DETAIL, cached.kind)
    }

    @Test
    fun artist500WithCacheReturnsCachedCopyAndApiError() = runTest {
        val info = ArtistInfo(artist = "Old", scrobbles = 5, position = 8, id = 1L)
        gateway.artistResult = MalojaResult.Success(info)
        val repo = repository()
        repo.artistDetail("Old")
        val cachedAt = now

        gateway.artistResult = MalojaResult.ApiError(
            MalojaApiError(statusCode = 500, type = "unknown_error"),
        )
        val result = repo.artistDetail("Old", forceRefresh = true)

        assertTrue(result is ViewerResult.Failure)
        val failure = result as ViewerResult.Failure
        assertTrue(failure.error is ViewerError.Api)
        assertEquals(500, (failure.error as ViewerError.Api).error.statusCode)
        assertEquals(info, failure.cachedData)
        assertEquals(cachedAt, failure.cachedFetchedAt)
    }

    @Test
    fun artist500WithoutCacheReturnsApiFailure() = runTest {
        gateway.artistResult = MalojaResult.ApiError(MalojaApiError(statusCode = 500))

        val result = repository().artistDetail("Unknown")

        assertTrue(result is ViewerResult.Failure)
        val failure = result as ViewerResult.Failure
        assertTrue(failure.error is ViewerError.Api)
        assertNull(failure.cachedData)
    }

    @Test
    fun artistNetworkErrorWithCacheReturnsCachedOffline() = runTest {
        val info = ArtistInfo(artist = "Offline", scrobbles = 3, id = 44L)
        gateway.artistResult = MalojaResult.Success(info)
        val repo = repository()
        repo.artistDetail("Offline")

        now += ViewerCachePolicy.DETAIL_TTL_MS + 1
        gateway.artistResult = MalojaResult.NetworkError(IOException("offline"))
        val result = repo.artistDetail("Offline")

        assertTrue(result is ViewerResult.Success)
        val success = result as ViewerResult.Success
        assertEquals(info, success.data)
        assertTrue(success.fromCache)
        assertTrue(success.offline)
    }

    @Test
    fun trackAndAlbumDetailsUseSeparateCacheKeysAndRoundTrip() = runTest {
        val trackInfo = TrackInfo(
            track = Track(artists = listOf("A", "B"), title = "Song"),
            scrobbles = 9,
            position = 4,
            id = 100L,
        )
        val albumInfo = AlbumInfo(
            album = Album(artists = listOf("A"), albumtitle = "Disc"),
            scrobbles = 20,
            position = 2,
            id = 200L,
        )
        gateway.trackResult = MalojaResult.Success(trackInfo)
        gateway.albumResult = MalojaResult.Success(albumInfo)
        val repo = repository()

        val trackFirst = repo.trackDetail(listOf("A", "B"), "Song")
        val albumFirst = repo.albumDetail(listOf("A"), "Disc")
        assertTrue(trackFirst is ViewerResult.Success)
        assertTrue(albumFirst is ViewerResult.Success)
        assertEquals(trackInfo, (trackFirst as ViewerResult.Success).data)
        assertEquals(albumInfo, (albumFirst as ViewerResult.Success).data)

        val trackSecond = repo.trackDetail(listOf("A", "B"), "Song")
        val albumSecond = repo.albumDetail(listOf("A"), "Disc")
        assertTrue((trackSecond as ViewerResult.Success).fromCache)
        assertTrue((albumSecond as ViewerResult.Success).fromCache)
        assertEquals(1, gateway.trackCalls)
        assertEquals(1, gateway.albumCalls)
        assertEquals(
            trackInfo,
            cache.get(ViewerCacheKeys.trackInfo(listOf("A", "B"), "Song"), TrackInfo.serializer())!!.data,
        )
        assertEquals(
            albumInfo,
            cache.get(ViewerCacheKeys.albumInfo(listOf("A"), "Disc"), AlbumInfo.serializer())!!.data,
        )
    }

    private class FakeDetailGateway : ViewerGateway {
        var artistResult: MalojaResult<ArtistInfo> = MalojaResult.Success(ArtistInfo())
        var trackResult: MalojaResult<TrackInfo> = MalojaResult.Success(TrackInfo())
        var albumResult: MalojaResult<AlbumInfo> = MalojaResult.Success(AlbumInfo())
        var artistCalls = 0
        var trackCalls = 0
        var albumCalls = 0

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
        ): MalojaResult<ScrobblesResponse> =
            MalojaResult.Success(ScrobblesResponse())

        override suspend fun artistInfo(artist: String): MalojaResult<ArtistInfo> {
            artistCalls += 1
            return artistResult
        }

        override suspend fun trackInfo(
            trackArtists: List<String>,
            title: String,
        ): MalojaResult<TrackInfo> {
            trackCalls += 1
            return trackResult
        }

        override suspend fun albumInfo(
            albumArtists: List<String>,
            albumTitle: String,
        ): MalojaResult<AlbumInfo> {
            albumCalls += 1
            return albumResult
        }

        override suspend fun resolveImage(type: ImageType, id: Long): ImageResolution =
            ImageResolution.Placeholder
    }
}
