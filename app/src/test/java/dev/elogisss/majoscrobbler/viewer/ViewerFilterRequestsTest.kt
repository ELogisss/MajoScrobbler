package dev.elogisss.majoscrobbler.viewer

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ViewerFilterRequestsTest {
    @Test
    fun requestClearDropsPendingRequestsAndEmitsClear() = runTest {
        val requests = ViewerFilterRequests()
        requests.requestCharts(ChartsFilterRequest(ChartEntity.ARTISTS))
        requests.requestHistory(HistoryFilterRequest())
        var emitted = 0
        val job = launch(UnconfinedTestDispatcher(testScheduler)) {
            requests.clearRequests.collect { emitted += 1 }
        }
        runCurrent()
        requests.requestClear()
        runCurrent()
        assertNull(requests.consumeCharts())
        assertNull(requests.consumeHistory())
        assertEquals(1, emitted)
        job.cancel()
    }
}
