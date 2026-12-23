package dev.elogisss.majoscrobbler.detection

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackPositionTest {
    @Test
    fun playingPositionAdvancesWithElapsedRealtimeAndSpeed() {
        assertEquals(
            40_000L,
            extrapolatedPositionMs(
                rawPositionMs = 10_000L,
                isPlaying = true,
                playbackSpeed = 1f,
                lastPositionUpdateTimeMs = 100_000L,
                nowElapsedRealtimeMs = 130_000L,
                durationMs = 200_000L,
            ),
        )
        assertEquals(
            20_000L,
            extrapolatedPositionMs(
                rawPositionMs = 0L,
                isPlaying = true,
                playbackSpeed = 2f,
                lastPositionUpdateTimeMs = 100_000L,
                nowElapsedRealtimeMs = 110_000L,
                durationMs = 200_000L,
            ),
        )
    }

    @Test
    fun playingPositionIsCappedAtKnownDuration() {
        assertEquals(
            45_000L,
            extrapolatedPositionMs(
                rawPositionMs = 10_000L,
                isPlaying = true,
                playbackSpeed = 1f,
                lastPositionUpdateTimeMs = 100_000L,
                nowElapsedRealtimeMs = 160_000L,
                durationMs = 45_000L,
            ),
        )
    }

    @Test
    fun pausedPositionDoesNotExtrapolate() {
        assertEquals(
            10_000L,
            extrapolatedPositionMs(
                rawPositionMs = 10_000L,
                isPlaying = false,
                playbackSpeed = 1f,
                lastPositionUpdateTimeMs = 100_000L,
                nowElapsedRealtimeMs = 130_000L,
                durationMs = 200_000L,
            ),
        )
    }

    @Test
    fun invalidLastPositionUpdateTimeDoesNotExtrapolate() {
        assertEquals(
            10_000L,
            extrapolatedPositionMs(
                rawPositionMs = 10_000L,
                isPlaying = true,
                playbackSpeed = 1f,
                lastPositionUpdateTimeMs = 0L,
                nowElapsedRealtimeMs = 130_000L,
                durationMs = 200_000L,
            ),
        )
        assertEquals(
            10_000L,
            extrapolatedPositionMs(
                rawPositionMs = 10_000L,
                isPlaying = true,
                playbackSpeed = 1f,
                lastPositionUpdateTimeMs = -1L,
                nowElapsedRealtimeMs = 130_000L,
                durationMs = 200_000L,
            ),
        )
    }

    @Test
    fun negativeRawPositionReturnsZeroWithoutExtrapolating() {
        assertEquals(
            0L,
            extrapolatedPositionMs(
                rawPositionMs = -5_000L,
                isPlaying = true,
                playbackSpeed = 1f,
                lastPositionUpdateTimeMs = 100_000L,
                nowElapsedRealtimeMs = 130_000L,
                durationMs = 200_000L,
            ),
        )
    }
}
