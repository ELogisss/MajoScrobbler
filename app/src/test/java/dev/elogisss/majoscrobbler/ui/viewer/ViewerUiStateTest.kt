package dev.elogisss.majoscrobbler.ui.viewer

import dev.elogisss.majoscrobbler.maloja.MalojaApiError
import dev.elogisss.majoscrobbler.viewer.ViewerError
import dev.elogisss.majoscrobbler.viewer.ViewerResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerUiStateTest {
    @Test
    fun successFromNetworkClearsErrorAndOffline() {
        val section = ViewerSection(
            data = "old",
            loading = true,
            offline = true,
            error = ViewerError.Network,
        )

        val result = section.withResult(
            ViewerResult.Success(data = "new", fromCache = false, offline = false, fetchedAt = 5L),
        )

        assertEquals("new", result.data)
        assertFalse(result.loading)
        assertFalse(result.offline)
        assertNull(result.error)
        assertEquals(5L, result.fetchedAt)
    }

    @Test
    fun successOfflineKeepsCachedDataAndMarksOffline() {
        val section = ViewerSection<String>(loading = true)

        val result = section.withResult(
            ViewerResult.Success(data = "cached", fromCache = true, offline = true, fetchedAt = 7L),
        )

        assertEquals("cached", result.data)
        assertTrue(result.offline)
        assertTrue(result.fromCache)
        assertNull(result.error)
    }

    @Test
    fun apiFailureKeepsExistingDataAndExposesError() {
        val section = ViewerSection(data = "shown", loading = true)

        val result = section.withResult(
            ViewerResult.Failure(
                error = ViewerError.Api(MalojaApiError(statusCode = 500)),
                cachedData = "cached",
                cachedFetchedAt = 9L,
            ),
        )

        assertEquals("shown", result.data)
        assertFalse(result.loading)
        assertTrue(result.error is ViewerError.Api)
        assertEquals(9L, result.fetchedAt)
        assertTrue(result.fromCache)
    }

    @Test
    fun networkFailureWithoutDataHasNullDataAndNetworkError() {
        val section = ViewerSection<String>(loading = true)

        val result = section.withResult(ViewerResult.Failure(ViewerError.Network))

        assertNull(result.data)
        assertFalse(result.hasData)
        assertFalse(result.loading)
        assertEquals(ViewerError.Network, result.error)
    }

    @Test
    fun cachedCallbackReplacesDataAndKeepsLoading() {
        val section = ViewerSection(data = "old", error = ViewerError.Network, offline = true)

        val result = section.withCached("cached", fetchedAt = 11L, loading = true)

        assertEquals("cached", result.data)
        assertTrue(result.fromCache)
        assertTrue(result.loading)
        assertFalse(result.offline)
        assertNull(result.error)
        assertEquals(11L, result.fetchedAt)
    }
}
