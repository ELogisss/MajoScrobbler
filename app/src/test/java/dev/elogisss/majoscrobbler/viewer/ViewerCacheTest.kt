package dev.elogisss.majoscrobbler.viewer

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.data.CachedResponse
import dev.elogisss.majoscrobbler.data.MajoScrobblerDatabase
import dev.elogisss.majoscrobbler.maloja.PulsePoint
import dev.elogisss.majoscrobbler.maloja.PulseResponse
import dev.elogisss.majoscrobbler.maloja.RangeInfo
import dev.elogisss.majoscrobbler.maloja.Scrobble
import dev.elogisss.majoscrobbler.maloja.ScrobblesResponse
import dev.elogisss.majoscrobbler.maloja.Track
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ViewerCacheTest {
    private lateinit var database: MajoScrobblerDatabase
    private lateinit var cache: ViewerCache

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, MajoScrobblerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        cache = ViewerCache(database.cachedResponseDao(), clock = { NOW })
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun pulseResponse(scrobbles: Int = 3): PulseResponse = PulseResponse(
        list = listOf(
            PulsePoint(
                range = RangeInfo(
                    fromString = "2026/1",
                    toStr = "2026/1",
                    fromStamp = 1L,
                    toStamp = 2L,
                    description = "January 2026",
                ),
                scrobbles = scrobbles,
                realScrobbles = scrobbles,
            ),
        ),
    )

    @Test
    fun putAndGetRoundTripThroughRoom() = runTest {
        val key = ViewerCacheKeys.pulse("thisyear", "month")
        val original = pulseResponse(scrobbles = 7)

        val fetchedAt = cache.put(
            key = key,
            kind = CacheKind.HOME_PULSE,
            serializer = PulseResponse.serializer(),
            value = original,
            now = NOW,
        )

        val row = database.cachedResponseDao().getByKey(key)
        assertNotNull(row)
        assertEquals(CacheKind.HOME_PULSE.name, row!!.kind)
        assertEquals(NOW, row.fetchedAt)
        assertEquals(row.payloadJson.toByteArray(Charsets.UTF_8).size.toLong(), row.sizeBytes)
        assertEquals(fetchedAt, NOW)

        val loaded = cache.get(key, PulseResponse.serializer(), now = NOW + 1_000)
        assertNotNull(loaded)
        assertEquals(original, loaded!!.data)
        assertEquals(NOW, loaded.fetchedAt)
        assertEquals(CacheKind.HOME_PULSE, loaded.kind)
        assertTrue(loaded.fresh)
    }

    @Test
    fun decodeToleratesUnknownFields() = runTest {
        val key = "scrobbles?page=0&perpage=1"
        val raw = """
            {
              "status": "ok",
              "unknown_future_field": true,
              "list": [{
                "time": 981173106,
                "track": {
                  "artists": ["A"],
                  "title": "T",
                  "unknown_track_field": 123
                },
                "duration": null,
                "origin": "client:test"
              }],
              "pagination": {
                "page": 0,
                "perpage": 1,
                "next_page": null,
                "prev_page": null
              }
            }
        """.trimIndent()
        cache.putRaw(key, CacheKind.HISTORY, raw, now = NOW)

        val loaded = cache.get(key, ScrobblesResponse.serializer(), now = NOW)
        assertNotNull(loaded)
        val scrobble = loaded!!.data.list.single()
        assertEquals(981173106L, scrobble.time)
        assertEquals("A", scrobble.track.artists.single())
        assertEquals("T", scrobble.track.title)
    }

    @Test
    fun ttlIsPerDataType() = runTest {
        cache.put(
            key = "pulse",
            kind = CacheKind.HOME_PULSE,
            serializer = PulseResponse.serializer(),
            value = pulseResponse(),
            now = NOW,
        )
        cache.putRaw("history", CacheKind.HISTORY, "{}", now = NOW)

        val homeAtLimit = cache.get(
            "pulse",
            PulseResponse.serializer(),
            now = NOW + ViewerCachePolicy.HOME_TTL_MS,
        )
        assertTrue(homeAtLimit!!.fresh)
        val homeExpired = cache.get(
            "pulse",
            PulseResponse.serializer(),
            now = NOW + ViewerCachePolicy.HOME_TTL_MS + 1,
        )
        assertFalse(homeExpired!!.fresh)

        val historyAtLimit = cache.get(
            "history",
            ScrobblesResponse.serializer(),
            now = NOW + ViewerCachePolicy.HISTORY_TTL_MS,
        )
        // "{}" is valid because all fields have defaults.
        assertNotNull(historyAtLimit)
        assertTrue(historyAtLimit!!.fresh)
        val historyExpired = cache.get(
            "history",
            ScrobblesResponse.serializer(),
            now = NOW + ViewerCachePolicy.HISTORY_TTL_MS + 1,
        )
        assertFalse(historyExpired!!.fresh)
        assertTrue(ViewerCachePolicy.HOME_TTL_MS > ViewerCachePolicy.HISTORY_TTL_MS)
    }

    @Test
    fun corruptedPayloadIsDeletedOnRead() = runTest {
        cache.putRaw("broken", CacheKind.CHARTS, "{not json", now = NOW)

        val loaded = cache.get("broken", ScrobblesResponse.serializer(), now = NOW)

        assertNull(loaded)
        assertNull(database.cachedResponseDao().getByKey("broken"))
    }

    @Test
    fun pruneRemovesEntriesOlderThanMaxAge() = runTest {
        val oldTime = NOW - ViewerCachePolicy.MAX_AGE_MS - 1
        cache.putRaw("old", CacheKind.CHARTS, "{}", now = oldTime)
        cache.putRaw("recent", CacheKind.CHARTS, "{}", now = NOW - 1_000)

        val result = cache.prune(now = NOW)

        assertEquals(1, result.removedByAge)
        assertEquals(0, result.removedByLimit)
        assertNull(database.cachedResponseDao().getByKey("old"))
        assertNotNull(database.cachedResponseDao().getByKey("recent"))
    }

    @Test
    fun pruneRemovesOldestWhenMaxEntriesIsExceeded() = runTest {
        val limited = ViewerCache(
            dao = database.cachedResponseDao(),
            clock = { NOW },
            maxEntries = 2,
            maxTotalBytes = 10_000,
        )
        limited.putRaw("first", CacheKind.CHARTS, "{}", now = 1_000)
        limited.putRaw("second", CacheKind.CHARTS, "{}", now = 2_000)
        limited.putRaw("third", CacheKind.CHARTS, "{}", now = 3_000)

        assertNull(database.cachedResponseDao().getByKey("first"))
        assertNotNull(database.cachedResponseDao().getByKey("second"))
        assertNotNull(database.cachedResponseDao().getByKey("third"))
        assertEquals(2, database.cachedResponseDao().count())
    }

    @Test
    fun pruneRemovesOldestWhenTotalBytesIsExceeded() = runTest {
        val payload = "x".repeat(60)
        val limited = ViewerCache(
            dao = database.cachedResponseDao(),
            clock = { NOW },
            maxEntries = 100,
            maxTotalBytes = 100,
        )
        limited.putRaw("old", CacheKind.CHARTS, payload, now = 1_000)
        limited.putRaw("new", CacheKind.CHARTS, payload, now = 2_000)

        assertNull(database.cachedResponseDao().getByKey("old"))
        assertNotNull(database.cachedResponseDao().getByKey("new"))
        assertTrue(database.cachedResponseDao().totalSizeBytes() <= 100)
    }

    @Test
    fun removeDeletesSingleEntry() = runTest {
        cache.putRaw("key", CacheKind.CHARTS, "{}", now = NOW)
        assertEquals(1, cache.remove("key"))
        assertNull(database.cachedResponseDao().getByKey("key"))
        assertEquals(0, cache.remove("key"))
    }

    @Test
    fun scrobbleResponseRoundTripsListAndPagination() = runTest {
        val response = ScrobblesResponse(
            list = listOf(
                Scrobble(
                    time = 123L,
                    track = Track(artists = listOf("Artist"), title = "Title"),
                ),
            ),
        )
        cache.put(
            key = "history",
            kind = CacheKind.HISTORY,
            serializer = ScrobblesResponse.serializer(),
            value = response,
            now = NOW,
        )
        val loaded = cache.get("history", ScrobblesResponse.serializer(), now = NOW)
        assertEquals(response, loaded!!.data)
    }

    @Test
    fun directDaoRowIsVisibleThroughCache() = runTest {
        database.cachedResponseDao().upsert(
            CachedResponse(
                cacheKey = "manual",
                kind = CacheKind.HOME_PULSE.name,
                payloadJson = viewerJson.encodeToString(PulseResponse.serializer(), pulseResponse()),
                fetchedAt = NOW,
                sizeBytes = 1,
            ),
        )
        assertNotNull(cache.get("manual", PulseResponse.serializer(), now = NOW))
    }

    @Test
    fun invalidateDataRemovesCachedResponsesButKeepsImages() = runTest {
        cache.putRaw("history", CacheKind.HISTORY, "{}", now = NOW)
        cache.putRaw("chart", CacheKind.CHARTS, "{}", now = NOW)
        cache.putRaw("pulse", CacheKind.HOME_PULSE, "{}", now = NOW)
        cache.putRaw("image", CacheKind.IMAGE, "\"url\"", now = NOW)
        cache.putRaw("placeholder", CacheKind.IMAGE_PLACEHOLDER, "\"x\"", now = NOW)
        val generation = cache.currentGeneration()

        cache.invalidateData()

        assertTrue(cache.currentGeneration() != generation)
        assertNull(database.cachedResponseDao().getByKey("history"))
        assertNull(database.cachedResponseDao().getByKey("chart"))
        assertNull(database.cachedResponseDao().getByKey("pulse"))
        assertNotNull(database.cachedResponseDao().getByKey("image"))
        assertNotNull(database.cachedResponseDao().getByKey("placeholder"))
    }

    private companion object {
        const val NOW = 1_700_000_000_000L
    }
}
