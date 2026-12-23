package dev.elogisss.majoscrobbler.ui.pending

import dev.elogisss.majoscrobbler.data.PendingScrobble
import dev.elogisss.majoscrobbler.data.ScrobbleStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingQueueStateTest {
    private fun item(status: ScrobbleStatus) = PendingScrobble(
        artists = listOf("Artista"),
        title = "Tema",
        time = 1L,
        status = status,
    )

    @Test
    fun retryIsEnabledWithPendingEvenWithoutFailed() {
        assertTrue(canRetryQueue(listOf(item(ScrobbleStatus.PENDING))))
    }

    @Test
    fun retryIsEnabledWithFailed() {
        assertTrue(canRetryQueue(listOf(item(ScrobbleStatus.FAILED))))
    }

    @Test
    fun retryIsDisabledWhenQueueIsEmpty() {
        assertFalse(canRetryQueue(emptyList()))
    }
}
