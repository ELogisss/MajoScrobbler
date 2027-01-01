package dev.elogisss.majoscrobbler.viewer

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.data.MajoScrobblerDatabase
import dev.elogisss.majoscrobbler.maloja.AlbumInfo
import dev.elogisss.majoscrobbler.maloja.ArtistInfo
import dev.elogisss.majoscrobbler.maloja.ChartsAlbumsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsArtistsResponse
import dev.elogisss.majoscrobbler.maloja.ChartsTracksResponse
import dev.elogisss.majoscrobbler.maloja.ImageType
import dev.elogisss.majoscrobbler.maloja.MalojaImages
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.TrackInfo
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.builtins.serializer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ViewerImagesTest {
    private lateinit var database: MajoScrobblerDatabase
    private lateinit var cache: ViewerCache
    private lateinit var gateway: FakeImageGateway
    private var now: Long = 1_700_000_000_000L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MajoScrobblerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        cache = ViewerCache(database.cachedResponseDao(), clock = { now })
        gateway = FakeImageGateway()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun repository(
        provider: suspend () -> ViewerGateway? = { gateway },
        resolveTimeoutMillis: Long = 1_000L,
        externalImagesEnabled: Boolean = false,
        maxConcurrentResolves: Int = ViewerImageRepository.DEFAULT_MAX_CONCURRENT_RESOLVES,
    ) =
        ViewerImageRepository(
            cache = cache,
            gatewayProvider = provider,
            baseUrlProvider = { "https://maloja.example" },
            clock = { now },
            resolveTimeoutMillis = resolveTimeoutMillis,
            externalImagesEnabledProvider = { externalImagesEnabled },
            maxConcurrentResolves = maxConcurrentResolves,
        )

    @Test
    fun invalidIdsReturnPlaceholderWithoutCallingGateway() = runTest {
        val repo = repository()

        assertTrue(repo.resolve(ImageType.ARTIST, null) is ImageResolution.Placeholder)
        assertTrue(repo.resolve(ImageType.TRACK, 0L) is ImageResolution.Placeholder)
        assertTrue(repo.resolve(ImageType.ALBUM, -5L) is ImageResolution.Placeholder)
        assertEquals(0, gateway.imageCalls)
    }

    @Test
    fun resolvedUrlIsCachedInMemoryAndOnDisk() = runTest {
        gateway.imageResult = ImageResolution.Url(
            "https://maloja.example/cacheimages/uuid-1",
            fromCache = false,
        )
        val repo = repository()

        val first = repo.resolve(ImageType.ARTIST, 688L)
        assertEquals(
            ImageResolution.Url("https://maloja.example/cacheimages/uuid-1", fromCache = false),
            first,
        )
        assertEquals(1, gateway.imageCalls)

        val second = repo.resolve(ImageType.ARTIST, 688L)
        assertTrue(second is ImageResolution.Url)
        assertTrue((second as ImageResolution.Url).fromCache)
        assertEquals(1, gateway.imageCalls)

        val newRepo = repository()
        val fromDisk = newRepo.resolve(ImageType.ARTIST, 688L)
        assertTrue(fromDisk is ImageResolution.Url)
        assertTrue((fromDisk as ImageResolution.Url).fromCache)
        assertEquals(1, gateway.imageCalls)
        assertEquals(
            CacheKind.IMAGE,
            cache.get(
                ViewerCacheKeys.image("https://maloja.example", ImageType.ARTIST, 688L),
                String.serializer(),
            )!!.kind,
        )
    }

    @Test
    fun staleResolvedUrlIsResolvedAgain() = runTest {
        gateway.imageResult = ImageResolution.Url(
            "https://maloja.example/cacheimages/first",
            fromCache = false,
        )
        val repo = repository()
        repo.resolve(ImageType.ALBUM, 719L)

        now += ViewerCachePolicy.IMAGE_TTL_MS + 1
        gateway.imageResult = ImageResolution.Url(
            "https://maloja.example/cacheimages/second",
            fromCache = false,
        )
        val result = repo.resolve(ImageType.ALBUM, 719L)

        assertEquals(
            ImageResolution.Url("https://maloja.example/cacheimages/second", fromCache = false),
            result,
        )
        assertEquals(2, gateway.imageCalls)
    }

    @Test
    fun placeholderIsCachedOnlyBriefly() = runTest {
        gateway.imageResult = ImageResolution.Placeholder
        val repo = repository()

        assertTrue(repo.resolve(ImageType.TRACK, 1008L) is ImageResolution.Placeholder)
        assertTrue(repo.resolve(ImageType.TRACK, 1008L) is ImageResolution.Placeholder)
        assertEquals(1, gateway.imageCalls)

        now += ViewerCachePolicy.IMAGE_PLACEHOLDER_TTL_MS + 1
        assertTrue(repo.resolve(ImageType.TRACK, 1008L) is ImageResolution.Placeholder)
        assertEquals(2, gateway.imageCalls)
    }

    @Test
    fun concurrentRequestsForSameImageShareSingleGatewayCall() = runTest {
        gateway.imageResult = ImageResolution.Url(
            "https://maloja.example/cacheimages/concurrent",
            fromCache = false,
        )
        gateway.resolveDelayMillis = 200L
        val repo = repository(resolveTimeoutMillis = 1_000L)

        val results = awaitAll(
            async { repo.resolve(ImageType.ARTIST, 688L) },
            async { repo.resolve(ImageType.ARTIST, 688L) },
        )

        assertTrue(results.all { it is ImageResolution.Url })
        assertEquals(1, gateway.imageCalls)
    }

    @Test
    fun concurrentImageResolutionsAreLimited() = runTest {
        gateway.imageResult = ImageResolution.Url(
            "https://maloja.example/cacheimages/image",
            fromCache = false,
        )
        gateway.resolveDelayMillis = 50L
        val repo = repository(resolveTimeoutMillis = 2_000L, maxConcurrentResolves = 2)

        val results = awaitAll(
            *(1L..5L).map { id ->
                async { repo.resolve(ImageType.ALBUM, id) }
            }.toTypedArray(),
        )

        assertTrue(results.all { it is ImageResolution.Url })
        assertEquals(5, gateway.imageCalls)
        assertTrue("maxActive=${gateway.maxActiveCalls}", gateway.maxActiveCalls <= 2)
    }

    @Test
    fun gatewayFailureBecomesErrorWithoutCrashing() = runTest {
        gateway.throwOnResolve = true

        assertTrue(repository().resolve(ImageType.ARTIST, 688L) is ImageResolution.Error)
    }

    @Test
    fun hangingGatewayTimesOutToErrorAndCanBeRetried() = runBlocking {
        gateway.hangOnResolve = true
        val repo = repository(resolveTimeoutMillis = 250L)

        val result = withTimeout(2_000L) { repo.resolve(ImageType.TRACK, 1008L) }

        assertTrue(result is ImageResolution.Error)
        assertEquals(1, gateway.imageCalls)

        gateway.hangOnResolve = false
        gateway.imageResult = ImageResolution.Url(
            "https://maloja.example/cacheimages/retry",
            fromCache = false,
        )
        val retry = withTimeout(2_000L) { repo.resolve(ImageType.TRACK, 1008L) }

        assertEquals(
            ImageResolution.Url("https://maloja.example/cacheimages/retry", fromCache = false),
            retry,
        )
        assertEquals(2, gateway.imageCalls)
    }

    @Test
    fun missingGatewayUsesCachedUrlOrPlaceholder() = runTest {
        gateway.imageResult = ImageResolution.Url(
            "https://maloja.example/cacheimages/uuid-2",
            fromCache = false,
        )
        repository().resolve(ImageType.ARTIST, 688L)

        val offline = repository(provider = { null })
        val cached = offline.resolve(ImageType.ARTIST, 688L)
        assertTrue(cached is ImageResolution.Url)
        assertTrue((cached as ImageResolution.Url).fromCache)

        val uncached = offline.resolve(ImageType.ARTIST, 999L)
        assertTrue(uncached is ImageResolution.Placeholder)
    }

    @Test
    fun externalHostUrlIsNeverAcceptedAsImage() = runTest {
        gateway.imageResult = ImageResolution.Url(
            "https://external.invalid/image.png",
            fromCache = false,
            external = true,
        )

        val result = repository().resolve(ImageType.ARTIST, 688L)

        assertTrue(result is ImageResolution.Placeholder)
        assertEquals(1, gateway.imageCalls)
    }

    @Test
    fun emptyResolvedStringBecomesPlaceholder() = runTest {
        gateway.imageResult = ImageResolution.Url("", fromCache = false)

        val result = repository().resolve(ImageType.ALBUM, 719L)

        assertTrue(result is ImageResolution.Placeholder)
    }

    @Test
    fun differentServerUsesDifferentCacheKey() = runTest {
        gateway.imageResult = ImageResolution.Url(
            "https://maloja.example/cacheimages/uuid-3",
            fromCache = false,
        )
        val first = repository()
        first.resolve(ImageType.ARTIST, 688L)

        gateway.imageResult = ImageResolution.Url(
            "https://other.example/cacheimages/uuid-4",
            fromCache = false,
        )
        val second = ViewerImageRepository(
            cache = cache,
            gatewayProvider = { gateway },
            baseUrlProvider = { "https://other.example" },
            clock = { now },
        )
        val result = second.resolve(ImageType.ARTIST, 688L)

        assertEquals(
            ImageResolution.Url("https://other.example/cacheimages/uuid-4", fromCache = false),
            result,
        )
        assertEquals(2, gateway.imageCalls)
    }

    @Test
    fun invalidateForcesNextResolutionToFetchAgain() = runTest {
        gateway.imageResult = ImageResolution.Url(
            "https://maloja.example/cacheimages/first",
            fromCache = false,
        )
        val repo = repository()
        assertTrue(repo.resolve(ImageType.ARTIST, 688L) is ImageResolution.Url)

        repo.invalidate(ImageType.ARTIST, 688L)
        gateway.imageResult = ImageResolution.Url(
            "https://maloja.example/cacheimages/second",
            fromCache = false,
        )
        val refreshed = repo.resolve(ImageType.ARTIST, 688L)

        assertEquals(
            ImageResolution.Url("https://maloja.example/cacheimages/second", fromCache = false),
            refreshed,
        )
        assertEquals(2, gateway.imageCalls)
    }

    @Test
    fun errorIsNotCachedAndCanBeRetried() = runTest {
        gateway.imageResult = ImageResolution.Error
        val repo = repository()

        assertTrue(repo.resolve(ImageType.ARTIST, 688L) is ImageResolution.Error)
        assertTrue(repo.resolve(ImageType.ARTIST, 688L) is ImageResolution.Error)

        assertEquals(2, gateway.imageCalls)
        assertEquals(
            null,
            cache.get(
                ViewerCacheKeys.image("https://maloja.example", ImageType.ARTIST, 688L),
                String.serializer(),
            ),
        )
    }

    @Test
    fun externalHttpsImageRequiresEnabledPrivacySettingAndRechecksOnRead() = runTest {
        gateway.imageResult = ImageResolution.Url(
            "https://cdn.external.example/image.jpg",
            fromCache = false,
            external = true,
        )

        val disabled = repository(externalImagesEnabled = false)
        assertTrue(disabled.resolve(ImageType.ARTIST, 688L) is ImageResolution.Placeholder)

        val enabled = repository(externalImagesEnabled = true)
        val resolved = enabled.resolve(ImageType.ARTIST, 689L)
        assertEquals(
            ImageResolution.Url(
                "https://cdn.external.example/image.jpg",
                fromCache = false,
                external = true,
            ),
            resolved,
        )
        val cached = enabled.resolve(ImageType.ARTIST, 689L) as ImageResolution.Url
        assertTrue(cached.fromCache)
        assertTrue(cached.external)

        // Si el usuario apaga el ajuste, una URL externa antigua de la caché no se devuelve.
        val disabledAgain = repository(externalImagesEnabled = false)
        assertTrue(disabledAgain.resolve(ImageType.ARTIST, 689L) is ImageResolution.Placeholder)
    }

    @Test
    fun externalHttpImageIsRejectedEvenWhenSettingIsEnabled() = runTest {
        gateway.imageResult = ImageResolution.Url(
            "http://cdn.external.example/image.jpg",
            fromCache = false,
            external = true,
        )

        val result = repository(externalImagesEnabled = true).resolve(ImageType.ARTIST, 688L)

        assertTrue(result is ImageResolution.Placeholder)
    }

    private class FakeImageGateway : ViewerGateway {
        var imageResult: ImageResolution = ImageResolution.Placeholder
        var throwOnResolve: Boolean = false
        var hangOnResolve: Boolean = false
        var resolveDelayMillis: Long = 0L
        var imageCalls: Int = 0
        var activeCalls: Int = 0
        var maxActiveCalls: Int = 0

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

        override suspend fun artistInfo(artist: String): MalojaResult<ArtistInfo> =
            MalojaResult.Success(ArtistInfo())

        override suspend fun trackInfo(
            trackArtists: List<String>,
            title: String,
        ): MalojaResult<TrackInfo> = MalojaResult.Success(TrackInfo())

        override suspend fun albumInfo(
            albumArtists: List<String>,
            albumTitle: String,
        ): MalojaResult<AlbumInfo> = MalojaResult.Success(AlbumInfo())

        override suspend fun resolveImage(type: ImageType, id: Long): ImageResolution {
            imageCalls += 1
            activeCalls += 1
            maxActiveCalls = maxOf(maxActiveCalls, activeCalls)
            try {
                if (resolveDelayMillis > 0L) delay(resolveDelayMillis)
                if (hangOnResolve) delay(5_000L)
                if (throwOnResolve) error("resolver exploded")
                return imageResult
            } finally {
                activeCalls -= 1
            }
        }
    }
}
