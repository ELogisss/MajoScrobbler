package dev.elogisss.majoscrobbler.scrobble

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrobbleTrackerTest {
    private val baseEpochMs = 1_700_000_000_000L

    private fun track(
        mediaId: String = "track-1",
        artists: List<String> = listOf("Artista"),
        title: String = "Canción",
        album: String? = "Álbum",
        durationMs: Long = 40_000L,
    ) = PlaybackTrack(
        mediaId = mediaId,
        artists = artists,
        title = title,
        album = album,
        durationMs = durationMs,
    )

    @Test
    fun trackWithExactlyMinimumDurationNeverScrobbles() {
        val tracker = ScrobbleTracker()
        val track = track(durationMs = 30_000L)
        tracker.onTrackObserved(track, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        var emitted: CompletedPlay? = null
        for (sec in 1..30) {
            emitted = tracker.onProgress(sec * 1_000L, isPlaying = true, atEpochMillis = baseEpochMs + sec * 1_000L)
                ?: emitted
        }

        assertNull(emitted)
        assertNull(tracker.onStopped())
    }

    @Test
    fun trackShorterThanMinimumNeverScrobbles() {
        val tracker = ScrobbleTracker()
        val track = track(durationMs = 20_000L)
        tracker.onTrackObserved(track, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        for (sec in 1..20) {
            assertNull(tracker.onProgress(sec * 1_000L, isPlaying = true, atEpochMillis = baseEpochMs + sec * 1_000L))
        }
        assertNull(tracker.onStopped())
    }

    @Test
    fun trackJustOverMinimumScrobblesAtHalfWithOriginalStartTime() {
        val tracker = ScrobbleTracker()
        val track = track(durationMs = 31_000L)
        tracker.onTrackObserved(track, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        val emitted = mutableListOf<CompletedPlay>()
        for (sec in 1..31) {
            tracker.onProgress(sec * 1_000L, isPlaying = true, atEpochMillis = baseEpochMs + sec * 1_000L)
                ?.let { emitted += it }
        }

        assertEquals(1, emitted.size)
        val completed = emitted.single()
        assertEquals(track, completed.track)
        assertEquals(16_000L, completed.playedMs)
        assertEquals(baseEpochMs / 1_000L, completed.startedAtEpochSeconds)
    }

    @Test
    fun emitsExactlyOnceWhenPlaybackReachesHalf() {
        val tracker = ScrobbleTracker()
        val track = track(durationMs = 40_000L)
        tracker.onTrackObserved(track, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        val emitted = mutableListOf<CompletedPlay>()
        for (sec in 1..40) {
            tracker.onProgress(sec * 1_000L, isPlaying = true, atEpochMillis = baseEpochMs + sec * 1_000L)
                ?.let { emitted += it }
        }

        assertEquals(1, emitted.size)
        assertEquals(20_000L, emitted.single().playedMs)
    }

    @Test
    fun longTrackScrobblesAtFourMinutesNotBefore() {
        val tracker = ScrobbleTracker()
        val track = track(durationMs = 600_000L)
        tracker.onTrackObserved(track, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        var emitted: CompletedPlay? = null
        var emittedAtSecond = -1
        for (sec in 1..300) {
            val completed = tracker.onProgress(
                sec * 1_000L,
                isPlaying = true,
                atEpochMillis = baseEpochMs + sec * 1_000L,
            )
            if (completed != null) {
                assertNull("should not emit twice", emitted)
                emitted = completed
                emittedAtSecond = sec
            }
        }

        assertNotNull(emitted)
        assertEquals(240, emittedAtSecond)
        assertEquals(240_000L, emitted!!.playedMs)
    }

    @Test
    fun customThresholdsAreRespected() {
        val thresholds = ScrobbleThresholds(
            minimumTrackDurationMs = 10_000L,
            fraction = 0.25,
            maxPlayTimeMs = 60_000L,
        )
        val tracker = ScrobbleTracker(thresholds)
        val track = track(durationMs = 20_000L)
        tracker.onTrackObserved(track, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        var completed: CompletedPlay? = null
        for (sec in 1..5) {
            completed = tracker.onProgress(
                sec * 1_000L,
                isPlaying = true,
                atEpochMillis = baseEpochMs + sec * 1_000L,
            ) ?: completed
        }

        assertNotNull(completed)
        assertEquals(5_000L, completed!!.playedMs)
    }

    @Test
    fun customMaxPlayTimeCapsLongTracks() {
        val thresholds = ScrobbleThresholds(
            minimumTrackDurationMs = 10_000L,
            fraction = 0.9,
            maxPlayTimeMs = 30_000L,
        )
        val tracker = ScrobbleTracker(thresholds)
        val track = track(durationMs = 600_000L)
        tracker.onTrackObserved(track, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        var emittedAtSecond = -1
        for (sec in 1..100) {
            if (tracker.onProgress(sec * 1_000L, true, baseEpochMs + sec * 1_000L) != null) {
                emittedAtSecond = sec
                break
            }
        }

        assertEquals(30, emittedAtSecond)
    }

    @Test
    fun invalidThresholdsAreRejected() {
        val builders = listOf<() -> ScrobbleThresholds>(
            { ScrobbleThresholds(fraction = 0.0) },
            { ScrobbleThresholds(fraction = 1.5) },
            { ScrobbleThresholds(minimumTrackDurationMs = -1L) },
            { ScrobbleThresholds(maxPlayTimeMs = 0L) },
            { ScrobbleThresholds(seekToleranceMs = -1L) },
            { ScrobbleThresholds(repeatStartToleranceMs = -1L) },
        )
        builders.forEach { build ->
            val error = runCatching { build() }.exceptionOrNull()
            assertTrue("expected IllegalArgumentException, got $error", error is IllegalArgumentException)
        }
    }

    @Test
    fun thresholdIsInclusiveAtExactlyHalf() {
        val tracker = ScrobbleTracker()
        val track = track(durationMs = 40_000L)
        tracker.onTrackObserved(track, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        for (sec in 1..19) {
            assertNull(tracker.onProgress(sec * 1_000L, true, baseEpochMs + sec * 1_000L))
        }
        val completed = tracker.onProgress(20_000L, true, baseEpochMs + 20_000L)

        assertNotNull(completed)
        assertEquals(20_000L, completed!!.playedMs)
    }

    @Test
    fun pauseTimeDoesNotCountTowardPlayTime() {
        val tracker = ScrobbleTracker()
        val track = track(durationMs = 40_000L)
        tracker.onTrackObserved(track, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        // 10 s reproduciendo.
        var lastTickAt = baseEpochMs
        for (sec in 1..10) {
            lastTickAt = baseEpochMs + sec * 1_000L
            assertNull(tracker.onProgress(sec * 1_000L, true, lastTickAt))
        }

        // Pausa de 60 s: la posición no cambia.
        assertNull(tracker.onProgress(10_000L, isPlaying = false, atEpochMillis = lastTickAt + 1_000L))
        val pausedPlayed = tracker.playedMs
        assertNull(tracker.onProgress(10_000L, isPlaying = false, atEpochMillis = lastTickAt + 60_000L))
        assertEquals(pausedPlayed, tracker.playedMs)

        // Reanuda: el tiempo en pausa no suma. Llega a 20 s reales a los 10 s más.
        var now = lastTickAt + 61_000L
        var emitted: CompletedPlay? = null
        for (step in 1..10) {
            now += 1_000L
            emitted = tracker.onProgress(10_000L + step * 1_000L, true, now) ?: emitted
        }

        assertNotNull(emitted)
        assertEquals(20_000L, emitted!!.playedMs)
        assertEquals(baseEpochMs / 1_000L, emitted.startedAtEpochSeconds)
    }

    @Test
    fun forwardSeekIsNotCountedAsPlayback() {
        val tracker = ScrobbleTracker()
        val track = track(durationMs = 40_000L)
        tracker.onTrackObserved(track, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        var now = baseEpochMs
        for (sec in 1..10) {
            now += 1_000L
            assertNull(tracker.onProgress(sec * 1_000L, true, now))
        }
        assertEquals(10_000L, tracker.playedMs)

        // Seek de 10 s a 35 s en 1 s real: solo cuenta ese segundo, no el salto.
        now += 1_000L
        assertNull(tracker.onProgress(35_000L, true, now))
        assertEquals(11_000L, tracker.playedMs)

        now += 1_000L
        assertNull(tracker.onProgress(36_000L, true, now))
        assertEquals(12_000L, tracker.playedMs)
    }

    @Test
    fun seekToEndDoesNotTriggerScrobble() {
        val tracker = ScrobbleTracker()
        val track = track(durationMs = 40_000L)
        tracker.onTrackObserved(track, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        tracker.onProgress(1_000L, true, baseEpochMs + 1_000L)
        // Seek directo al final con solo 2 s escuchados.
        assertNull(tracker.onProgress(40_000L, true, baseEpochMs + 2_000L))
        assertNull(tracker.onStopped())
    }

    @Test
    fun backwardSeekKeepsAccumulatedPlay() {
        val tracker = ScrobbleTracker()
        val track = track(durationMs = 40_000L)
        tracker.onTrackObserved(track, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        var now = baseEpochMs
        for (sec in 1..10) {
            now += 1_000L
            assertNull(tracker.onProgress(sec * 1_000L, true, now))
        }
        assertEquals(10_000L, tracker.playedMs)

        // Seek atrás hasta 5 s (fuera de la zona de reinicio): no suma ni borra lo reproducido.
        now += 1_000L
        assertNull(tracker.onProgress(5_000L, true, now))
        assertEquals(10_000L, tracker.playedMs)

        // 10 s reales desde 5 s hasta 15 s: total 20 s = 50 %.
        var emitted: CompletedPlay? = null
        for (sec in 6..15) {
            now += 1_000L
            emitted = tracker.onProgress(sec * 1_000L, true, now) ?: emitted
        }
        assertNotNull(emitted)
        assertEquals(20_000L, emitted!!.playedMs)
    }

    @Test
    fun repeatOfSameTrackStartsNewSessionWithNewStartTime() {
        val tracker = ScrobbleTracker()
        val track = track(durationMs = 40_000L)
        tracker.onTrackObserved(track, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        val emitted = mutableListOf<CompletedPlay>()
        var now = baseEpochMs
        for (sec in 1..25) {
            now += 1_000L
            tracker.onProgress(sec * 1_000L, true, now)?.let { emitted += it }
        }
        assertEquals(1, emitted.size)

        // La pista vuelve al inicio (repetición): nueva sesión con su propio timestamp.
        val repeatAtMs = now + 20_000L
        assertNull(tracker.onProgress(0L, true, repeatAtMs))
        assertEquals(0L, tracker.playedMs)

        now = repeatAtMs
        for (sec in 1..20) {
            now += 1_000L
            tracker.onProgress(sec * 1_000L, true, now)?.let { emitted += it }
        }

        assertEquals(2, emitted.size)
        assertEquals(baseEpochMs / 1_000L, emitted[0].startedAtEpochSeconds)
        assertEquals(repeatAtMs / 1_000L, emitted[1].startedAtEpochSeconds)
        assertEquals(20_000L, emitted[1].playedMs)
    }

    @Test
    fun repeatDetectedWhenSameTrackIsReportedAgainFromTheStart() {
        val tracker = ScrobbleTracker()
        val track = track(durationMs = 40_000L)
        tracker.onTrackObserved(track, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        var now = baseEpochMs
        val emitted = mutableListOf<CompletedPlay>()
        for (sec in 1..22) {
            now += 1_000L
            tracker.onProgress(sec * 1_000L, true, now)?.let { emitted += it }
        }
        assertEquals(1, emitted.size)
        assertEquals(22_000L, tracker.playedMs)

        val restartAtMs = now + 5_000L
        // El reproductor vuelve a anunciar la misma pista con posición 0.
        assertNull(tracker.onTrackObserved(track, positionMs = 0L, isPlaying = true, atEpochMillis = restartAtMs))
        assertEquals(0L, tracker.playedMs)

        now = restartAtMs
        for (sec in 1..20) {
            now += 1_000L
            tracker.onTrackObserved(track, positionMs = sec * 1_000L, isPlaying = true, atEpochMillis = now)
                ?.let { emitted += it }
        }

        assertEquals(2, emitted.size)
        assertEquals(restartAtMs / 1_000L, emitted[1].startedAtEpochSeconds)
    }

    @Test
    fun trackChangeBeforeThresholdEmitsNothingAndNewTrackStartsFresh() {
        val tracker = ScrobbleTracker()
        val first = track(mediaId = "a", title = "Primera", durationMs = 40_000L)
        val second = track(mediaId = "b", title = "Segunda", durationMs = 40_000L)
        tracker.onTrackObserved(first, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        var now = baseEpochMs
        for (sec in 1..10) {
            now += 1_000L
            assertNull(tracker.onProgress(sec * 1_000L, true, now))
        }

        val changeAtMs = now + 1_000L
        assertNull(tracker.onTrackObserved(second, positionMs = 0L, isPlaying = true, atEpochMillis = changeAtMs))

        // La segunda pista empieza de cero: necesita sus propios 20 s.
        now = changeAtMs
        var emitted: CompletedPlay? = null
        for (sec in 1..19) {
            now += 1_000L
            assertNull(tracker.onProgress(sec * 1_000L, true, now))
        }
        now += 1_000L
        emitted = tracker.onProgress(20_000L, true, now)

        assertNotNull(emitted)
        assertEquals(second, emitted!!.track)
        assertEquals(20_000L, emitted.playedMs)
        assertEquals(changeAtMs / 1_000L, emitted.startedAtEpochSeconds)
    }

    @Test
    fun changingTrackAfterScrobbleDoesNotDuplicateOrLeakPlayTime() {
        val tracker = ScrobbleTracker()
        val first = track(mediaId = "a", title = "Primera", durationMs = 40_000L)
        val second = track(mediaId = "b", title = "Segunda", durationMs = 40_000L)
        tracker.onTrackObserved(first, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        var now = baseEpochMs
        val emitted = mutableListOf<CompletedPlay>()
        for (sec in 1..25) {
            now += 1_000L
            tracker.onProgress(sec * 1_000L, true, now)?.let { emitted += it }
        }
        assertEquals(1, emitted.size)

        now += 1_000L
        assertNull(tracker.onTrackObserved(second, positionMs = 0L, isPlaying = true, atEpochMillis = now))
        assertEquals(0L, tracker.playedMs)

        for (sec in 1..19) {
            now += 1_000L
            assertNull(tracker.onProgress(sec * 1_000L, true, now))
        }
        now += 1_000L
        val secondScrobble = tracker.onProgress(20_000L, true, now)
        assertNotNull(secondScrobble)
        emitted += secondScrobble!!
        assertEquals(second, secondScrobble.track)
        assertEquals(2, emitted.size)
    }

    @Test
    fun stoppingBeforeThresholdDiscardsSession() {
        val tracker = ScrobbleTracker()
        val track = track(durationMs = 40_000L)
        tracker.onTrackObserved(track, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        var now = baseEpochMs
        for (sec in 1..15) {
            now += 1_000L
            assertNull(tracker.onProgress(sec * 1_000L, true, now))
        }

        assertNull(tracker.onStopped())
        assertFalse(tracker.isActive)
        assertNull(tracker.onProgress(16_000L, true, now + 1_000L))
    }

    @Test
    fun unknownDurationDoesNotDiscardProgressUntilRealDurationArrives() {
        val tracker = ScrobbleTracker()
        val unknownDuration = track(album = null, durationMs = 0L)
        val knownDuration = track(durationMs = 40_000L)
        tracker.onTrackObserved(unknownDuration, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        var now = baseEpochMs
        for (sec in 1..19) {
            now += 1_000L
            assertNull(tracker.onProgress(sec * 1_000L, true, now))
        }
        assertEquals(19_000L, tracker.playedMs)

        // Llega la duración real con la misma pista: el progreso acumulado se conserva.
        now += 1_000L
        val completed = tracker.onTrackObserved(
            knownDuration,
            positionMs = 20_000L,
            isPlaying = true,
            atEpochMillis = now,
        )

        assertNotNull(completed)
        assertEquals(20_000L, completed!!.playedMs)
        assertEquals(knownDuration, completed.track)
    }

    @Test
    fun negativeDurationIsTreatedAsUnknownAndNeverCorruptsPlayedMs() {
        val tracker = ScrobbleTracker()
        val track = track(durationMs = -1L)
        tracker.onTrackObserved(track, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        var now = baseEpochMs
        var emitted: CompletedPlay? = null
        for (sec in 1..35) {
            now += 1_000L
            emitted = tracker.onProgress(sec * 1_000L, true, now) ?: emitted
        }

        assertNull(emitted)
        assertEquals(35_000L, tracker.playedMs)
    }

    @Test
    fun startingMidTrackOnlyCountsPlaybackFromThatPosition() {
        val tracker = ScrobbleTracker()
        val track = track(durationMs = 100_000L)
        tracker.onTrackObserved(
            track,
            positionMs = 40_000L,
            isPlaying = true,
            atEpochMillis = baseEpochMs,
        )

        // 50 % de 100 s = 50 s; escuchados 50 s desde la posición 40 s.
        var now = baseEpochMs
        var emitted: CompletedPlay? = null
        for (sec in 1..50) {
            now += 1_000L
            emitted = tracker.onProgress(40_000L + sec * 1_000L, true, now) ?: emitted
            if (sec < 50) assertNull(emitted)
        }

        assertNotNull(emitted)
        assertEquals(50_000L, emitted!!.playedMs)
    }

    @Test
    fun metadataRefreshOfSameTrackDoesNotResetProgress() {
        val tracker = ScrobbleTracker()
        val initial = track(album = null, durationMs = 40_000L)
        val refreshed = track(album = "Álbum revelado", durationMs = 40_000L)
        tracker.onTrackObserved(initial, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        var now = baseEpochMs
        for (sec in 1..10) {
            now += 1_000L
            assertNull(tracker.onProgress(sec * 1_000L, true, now))
        }

        now += 1_000L
        assertNull(tracker.onTrackObserved(refreshed, positionMs = 11_000L, isPlaying = true, atEpochMillis = now))
        assertEquals(11_000L, tracker.playedMs)

        var emitted: CompletedPlay? = null
        for (sec in 12..20) {
            now += 1_000L
            emitted = tracker.onProgress(sec * 1_000L, true, now) ?: emitted
        }

        assertNotNull(emitted)
        assertEquals(refreshed, emitted!!.track)
        assertEquals(baseEpochMs / 1_000L, emitted.startedAtEpochSeconds)
    }

    @Test
    fun progressWithoutTrackIsIgnored() {
        val tracker = ScrobbleTracker()
        assertNull(tracker.onProgress(1_000L, true, baseEpochMs))
        assertNull(tracker.onStopped())
        assertFalse(tracker.isActive)
        assertEquals(0L, tracker.playedMs)
    }

    @Test
    fun resetDiscardsSessionWithoutEmitting() {
        val tracker = ScrobbleTracker()
        val track = track(durationMs = 40_000L)
        tracker.onTrackObserved(track, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        var now = baseEpochMs
        for (sec in 1..10) {
            now += 1_000L
            assertNull(tracker.onProgress(sec * 1_000L, true, now))
        }
        tracker.reset()
        assertFalse(tracker.isActive)
        assertNull(tracker.onProgress(26_000L, true, now + 1_000L))
    }

    @Test
    fun trackChangeCreditsElapsedClockTimeWithoutProgressEvents() {
        val tracker = ScrobbleTracker()
        val first = track(mediaId = "a", title = "Primera", durationMs = 240_000L)
        val second = track(mediaId = "b", title = "Segunda", durationMs = 240_000L)

        assertNull(tracker.onTrackObserved(first, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs))
        val completed = tracker.onTrackObserved(
            second,
            positionMs = 0L,
            isPlaying = true,
            atEpochMillis = baseEpochMs + 180_000L,
        )

        assertNotNull(completed)
        assertEquals(first, completed!!.track)
        assertEquals(180_000L, completed.playedMs)
        assertEquals(baseEpochMs / 1_000L, completed.startedAtEpochSeconds)
    }

    @Test
    fun pausedTrackChangeOnlyCreditsPlayedTimeBeforePause() {
        val tracker = ScrobbleTracker()
        val first = track(mediaId = "a", title = "Primera", durationMs = 240_000L)
        val second = track(mediaId = "b", title = "Segunda", durationMs = 240_000L)
        tracker.onTrackObserved(first, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        // Pausa en t = 1 min tras 1 min sonando.
        assertNull(
            tracker.onProgress(
                positionMs = 60_000L,
                isPlaying = false,
                atEpochMillis = baseEpochMs + 60_000L,
            ),
        )
        // Cambio de pista en t = 5 min: solo sonó 1 min de 4, no llega al 50 %.
        val completed = tracker.onTrackObserved(
            second,
            positionMs = 0L,
            isPlaying = true,
            atEpochMillis = baseEpochMs + 300_000L,
        )

        assertNull(completed)
    }

    @Test
    fun onStoppedCreditsElapsedClockTimeWithoutIntermediateEvents() {
        val tracker = ScrobbleTracker()
        val first = track(durationMs = 240_000L)
        tracker.onTrackObserved(first, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        val completed = tracker.onStopped(atEpochMillis = baseEpochMs + 180_000L)

        assertNotNull(completed)
        assertEquals(first, completed!!.track)
        assertEquals(180_000L, completed.playedMs)
    }

    @Test
    fun zeroPlaybackSpeedDoesNotCreditClockTime() {
        val tracker = ScrobbleTracker()
        val first = track(mediaId = "a", title = "Primera", durationMs = 240_000L)
        val second = track(mediaId = "b", title = "Segunda", durationMs = 240_000L)
        tracker.onTrackObserved(
            first,
            positionMs = 0L,
            isPlaying = true,
            atEpochMillis = baseEpochMs,
            playbackSpeed = 0f,
        )

        val completed = tracker.onTrackObserved(
            second,
            positionMs = 0L,
            isPlaying = true,
            atEpochMillis = baseEpochMs + 180_000L,
            playbackSpeed = 1f,
        )

        assertNull(completed)
    }

    @Test
    fun forwardSeekWithSparseEventsStillCountsOnlyElapsedClock() {
        val tracker = ScrobbleTracker()
        val first = track(durationMs = 240_000L)
        tracker.onTrackObserved(first, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        // Seek al final tras 10 s reales: no debe contar el salto de posición.
        assertNull(
            tracker.onProgress(
                positionMs = 230_000L,
                isPlaying = true,
                atEpochMillis = baseEpochMs + 10_000L,
            ),
        )
        assertEquals(10_000L, tracker.playedMs)
        assertNull(tracker.onStopped(atEpochMillis = baseEpochMs + 20_000L))
    }

    @Test
    fun clockCreditAtTrackChangeIsCappedAtTrackDuration() {
        val tracker = ScrobbleTracker()
        val first = track(mediaId = "a", title = "Primera", durationMs = 40_000L)
        val second = track(mediaId = "b", title = "Segunda", durationMs = 40_000L)
        tracker.onTrackObserved(first, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        val completed = tracker.onTrackObserved(
            second,
            positionMs = 0L,
            isPlaying = true,
            atEpochMillis = baseEpochMs + 300_000L,
        )

        assertNotNull(completed)
        assertEquals(40_000L, completed!!.playedMs)
    }

    @Test
    fun fasterPlaybackWithSparseEventsCreditsMediaTimeNotWallClock() {
        val tracker = ScrobbleTracker()
        val track = track(durationMs = 100_000L)
        tracker.onTrackObserved(
            track,
            positionMs = 0L,
            isPlaying = true,
            atEpochMillis = baseEpochMs,
            playbackSpeed = 2f,
        )

        var completed: CompletedPlay? = null
        for (step in 1..5) {
            completed = tracker.onProgress(
                positionMs = (step * 10_000L),
                isPlaying = true,
                atEpochMillis = baseEpochMs + step * 5_000L,
                playbackSpeed = 2f,
            ) ?: completed
            if (step < 5) assertNull(completed)
        }

        assertNotNull(completed)
        assertEquals(50_000L, completed!!.playedMs)
    }

    @Test
    fun stalledPositionWhilePlayingStillCreditsElapsedMediaTime() {
        val tracker = ScrobbleTracker()
        val track = track(durationMs = 40_000L)
        tracker.onTrackObserved(track, positionMs = 0L, isPlaying = true, atEpochMillis = baseEpochMs)

        assertNull(tracker.onProgress(0L, isPlaying = true, atEpochMillis = baseEpochMs + 10_000L))
        assertEquals(10_000L, tracker.playedMs)

        assertNull(tracker.onProgress(0L, isPlaying = true, atEpochMillis = baseEpochMs + 19_000L))
        val completed = tracker.onProgress(0L, isPlaying = true, atEpochMillis = baseEpochMs + 20_000L)
        assertNotNull(completed)
        assertEquals(20_000L, completed!!.playedMs)
    }

    @Test
    fun pauseAfterFasterPlaybackCreditsScaledClockTime() {
        val tracker = ScrobbleTracker()
        val track = track(durationMs = 100_000L)
        tracker.onTrackObserved(
            track,
            positionMs = 0L,
            isPlaying = true,
            atEpochMillis = baseEpochMs,
            playbackSpeed = 2f,
        )

        assertNull(
            tracker.onProgress(
                positionMs = 20_000L,
                isPlaying = false,
                atEpochMillis = baseEpochMs + 10_000L,
                playbackSpeed = 0f,
            ),
        )
        assertEquals(20_000L, tracker.playedMs)
    }
}
