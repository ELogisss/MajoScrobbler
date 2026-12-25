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
    fun newCacheKindsUseConfiguredTtls() {
        assertEquals(60_000L, CacheKind.SEARCH.ttlMillis)
        assertEquals(15 * 60_000L, CacheKind.INSIGHTS.ttlMillis)
        assertEquals(15 * 60_000L, CacheKind.TOP_HISTORY.ttlMillis)
        assertEquals(60_000L, CacheKind.SCROBBLES_COUNT.ttlMillis)
        assertEquals(60_000L, ViewerCachePolicy.SEARCH_TTL_MS)
        assertEquals(15 * 60_000L, ViewerCachePolicy.INSIGHTS_TTL_MS)
        assertEquals(15 * 60_000L, ViewerCachePolicy.TOP_HISTORY_TTL_MS)
        assertEquals(60_000L, ViewerCachePolicy.SCROBBLES_COUNT_TTL_MS)
    }

    @Test
    fun queryCacheKeysRemainCompatibleWithLegacyKeys() {
        assertEquals(
            ViewerCacheKeys.pulse("thisyear", "month"),
            ViewerCacheKeys.pulse(PulseQuery(inRange = "thisyear", step = "month")),
        )
        assertEquals(
            ViewerCacheKeys.chartArtists("2026"),
            ViewerCacheKeys.chartArtists(ChartQuery(inRange = "2026")),
        )
        assertEquals(
            ViewerCacheKeys.scrobbles(0, 25, artist = "Ado"),
            ViewerCacheKeys.scrobbles(
                ScrobblesQuery(filter = EntityFilter.Artist("Ado")),
            ),
        )
    }

    @Test
    fun queryCacheKeysIncludeEveryFilterRangeFlagAndPage() {
        val basePulse = PulseQuery(
            from = "2025/01/01",
            until = "2025/12/31",
            inRange = "2025",
            step = "week",
            stepN = 2,
            trail = 2,
            cumulative = true,
            filter = EntityFilter.Artist("Ado", associated = true),
            associated = false,
            separate = true,
            page = 1,
            perpage = 10,
        )
        val pulseVariants = listOf(
            basePulse,
            basePulse.copy(from = "2024/01/01"),
            basePulse.copy(until = "2025/11/30"),
            basePulse.copy(inRange = "2024"),
            basePulse.copy(step = "month"),
            basePulse.copy(stepN = 3),
            basePulse.copy(trail = 1),
            basePulse.copy(cumulative = false),
            basePulse.copy(filter = EntityFilter.Artist("Other", associated = true)),
            basePulse.copy(filter = EntityFilter.Artist("Ado", associated = false)),
            basePulse.copy(filter = EntityFilter.Track(listOf("Ado"), "Song")),
            basePulse.copy(filter = EntityFilter.Album(listOf("Ado"), "Disc")),
            basePulse.copy(separate = false),
            basePulse.copy(page = 2),
            basePulse.copy(perpage = 20),
            basePulse.copy(filter = EntityFilter.Track(listOf("Ado", "Giga"), "Song")),
        )
        assertEquals(pulseVariants.size, pulseVariants.map(ViewerCacheKeys::pulse).toSet().size)

        val basePerformance = PerformanceQuery(
            from = "2025/01/01",
            until = "2025/12/31",
            inRange = "2025",
            step = "week",
            stepN = 2,
            trail = 2,
            cumulative = true,
            filter = EntityFilter.Album(listOf("Ado"), "Disc"),
            associated = true,
            separate = true,
        )
        val performanceVariants = listOf(
            basePerformance,
            basePerformance.copy(from = "2024/01/01"),
            basePerformance.copy(until = "2025/11/30"),
            basePerformance.copy(inRange = "2024"),
            basePerformance.copy(step = "month"),
            basePerformance.copy(stepN = 3),
            basePerformance.copy(trail = 1),
            basePerformance.copy(cumulative = false),
            basePerformance.copy(filter = EntityFilter.Album(listOf("Other"), "Disc")),
            basePerformance.copy(filter = EntityFilter.Artist("Ado")),
            basePerformance.copy(separate = false),
            basePerformance.copy(associated = false),
        )
        assertEquals(
            performanceVariants.size,
            performanceVariants.map(ViewerCacheKeys::performance).toSet().size,
        )

        val baseTop = TopHistoryQuery(
            from = "2024/01/01",
            until = "2026/12/31",
            inRange = "2026",
            step = "week",
            stepN = 2,
            trail = 2,
            cumulative = true,
            separate = true,
            page = 1,
            perpage = 50,
        )
        val topVariants = listOf(
            baseTop,
            baseTop.copy(from = "2023/01/01"),
            baseTop.copy(until = "2025/12/31"),
            baseTop.copy(inRange = "2025"),
            baseTop.copy(step = "month"),
            baseTop.copy(stepN = 1),
            baseTop.copy(trail = 3),
            baseTop.copy(cumulative = false),
            baseTop.copy(separate = false),
            baseTop.copy(page = 2),
            baseTop.copy(perpage = 100),
        )
        assertEquals(
            topVariants.size,
            topVariants.map { ViewerCacheKeys.top(TopHistoryEntity.ARTISTS, it) }.toSet().size,
        )
        assertEquals(
            TopHistoryEntity.entries.size,
            TopHistoryEntity.entries.map { ViewerCacheKeys.top(it, baseTop) }.toSet().size,
        )

        val baseScrobbles = ScrobblesQuery(
            page = 1,
            perpage = 25,
            inRange = "2026",
            filter = EntityFilter.Track(listOf("Ado", "Giga"), "Song"),
            associated = true,
            reverse = true,
        )
        val scrobbleVariants = listOf(
            baseScrobbles,
            baseScrobbles.copy(page = 2),
            baseScrobbles.copy(perpage = 50),
            baseScrobbles.copy(inRange = "2025"),
            baseScrobbles.copy(filter = EntityFilter.Track(listOf("Ado"), "Song")),
            baseScrobbles.copy(filter = EntityFilter.Track(listOf("Ado", "Giga"), "Other")),
            baseScrobbles.copy(filter = EntityFilter.Artist("Ado")),
            baseScrobbles.copy(filter = EntityFilter.Album(listOf("Ado"), "Disc")),
            baseScrobbles.copy(associated = false),
            baseScrobbles.copy(reverse = false),
        )
        assertEquals(scrobbleVariants.size, scrobbleVariants.map(ViewerCacheKeys::scrobbles).toSet().size)
        val countVariants = listOf(
            baseScrobbles,
            baseScrobbles.copy(inRange = "2025"),
            baseScrobbles.copy(filter = EntityFilter.Artist("Ado")),
            baseScrobbles.copy(associated = false),
        )
        assertEquals(
            countVariants.size,
            countVariants.map(ViewerCacheKeys::numScrobbles).toSet().size,
        )

        val baseChart = ChartQuery(
            inRange = "2026",
            separate = true,
            filter = EntityFilter.Artist("Ado", associated = true),
        )
        val chartVariants = listOf(
            baseChart,
            baseChart.copy(inRange = "2025"),
            baseChart.copy(separate = false),
            baseChart.copy(filter = EntityFilter.Artist("Other", associated = true)),
            baseChart.copy(filter = EntityFilter.Artist("Ado", associated = false)),
            baseChart.copy(filter = EntityFilter.Album(listOf("Ado"), "Disc")),
        )
        assertEquals(
            chartVariants.size,
            chartVariants.map(ViewerCacheKeys::chartArtists).toSet().size,
        )
        assertEquals(
            chartVariants.size,
            chartVariants.map(ViewerCacheKeys::chartAlbums).toSet().size,
        )
        assertEquals(
            chartVariants.size,
            chartVariants.map(ViewerCacheKeys::chartTracks).toSet().size,
        )
        assertEquals(
            2,
            setOf(
                ViewerCacheKeys.search("Ado", 5),
                ViewerCacheKeys.search("Ado", 8),
            ).size,
        )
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
