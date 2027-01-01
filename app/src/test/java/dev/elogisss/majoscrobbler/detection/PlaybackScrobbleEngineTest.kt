package dev.elogisss.majoscrobbler.detection

import dev.elogisss.majoscrobbler.data.ScrobbleStatus
import dev.elogisss.majoscrobbler.rules.ScrobbleRule
import dev.elogisss.majoscrobbler.rules.ScrobbleRulesConfig
import dev.elogisss.majoscrobbler.settings.ArtistSeparators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackScrobbleEngineTest {
    private val engine = PlaybackScrobbleEngine()

    private fun snapshot(
        title: String = "Canción",
        artists: List<String> = listOf("Artista"),
        packageName: String = "com.example.music",
        mediaId: String = "track-1",
        durationMs: Long = 200_000L,
        positionMs: Long = 0L,
        isPlaying: Boolean = true,
        atMs: Long = 1_000_000L,
        stopped: Boolean = false,
        albumArtists: List<String> = emptyList(),
        metadataKeys: Set<String> = emptySet(),
        sessionId: String = packageName,
        isRemote: Boolean = false,
    ) = PlaybackSnapshot(
        packageName = packageName,
        mediaId = mediaId,
        title = title,
        artists = artists,
        album = "Álbum",
        durationMs = durationMs,
        positionMs = positionMs,
        isPlaying = isPlaying,
        atEpochMillis = atMs,
        stopped = stopped,
        albumArtists = albumArtists,
        metadataKeys = metadataKeys,
        sessionId = sessionId,
        isRemote = isRemote,
    )

    @Test
    fun ignoresMissingTitleOrArtist() {
        assertNull(engine.onSnapshot(snapshot(title = " ")))
        assertNull(engine.onSnapshot(snapshot(artists = emptyList())))
        assertNull(engine.onSnapshot(snapshot(artists = listOf("  "))))
    }

    @Test
    fun emitsAfterHalfTheTrackAndConvertsToPendingScrobble() {
        assertNull(engine.onSnapshot(snapshot(positionMs = 0L, atMs = 1_000_000L)))
        // 100 s de una pista de 200 s = 50 %.
        val completed = engine.onSnapshot(snapshot(positionMs = 100_000L, atMs = 1_100_000L))

        assertNotNull(completed)
        val pending = completed!!.toPendingScrobble()
        assertEquals(listOf("Artista"), pending.artists)
        assertEquals("Canción", pending.title)
        assertEquals("Álbum", pending.album)
        assertEquals(100L, pending.durationSeconds)
        assertEquals(200L, pending.lengthSeconds)
        assertEquals(1_000L, pending.time)
        assertEquals(ScrobbleStatus.PENDING, pending.status)
    }

    @Test
    fun albumArtistsPropagateFromSnapshotToPendingScrobble() {
        assertNull(engine.onSnapshot(snapshot(positionMs = 0L, atMs = 1_000_000L)))
        val completed = engine.onSnapshot(
            snapshot(
                positionMs = 100_000L,
                atMs = 1_100_000L,
                albumArtists = listOf("  Artista del álbum  ", " "),
            ),
        )

        assertNotNull(completed)
        assertEquals(listOf("Artista del álbum"), completed!!.track.albumArtists)
        val pending = completed.toPendingScrobble()
        assertEquals(listOf("Artista del álbum"), pending.albumArtists)
    }

    @Test
    fun metadataTextListKeepsSingleAlbumArtistAndDropsBlank() {
        assertEquals(emptyList<String>(), metadataTextList(null))
        assertEquals(emptyList<String>(), metadataTextList("   "))
        assertEquals(listOf("Artista del álbum"), metadataTextList(" Artista del álbum "))
    }

    @Test
    fun metadataTextListSplitsConfiguredArtistSeparators() {
        assertEquals(
            listOf("A", "B", "C", "D"),
            metadataTextList(
                "A, B & C feat. D",
                ArtistSeparators(comma = true, ampersand = true, feat = true, cross = false),
            ),
        )
        assertEquals(
            listOf("A & B", "C"),
            metadataTextList(
                "A & B, C",
                ArtistSeparators(comma = true, ampersand = false, feat = false, cross = false),
            ),
        )
    }

    @Test
    fun shortTracksNeverEmit() {
        assertNull(engine.onSnapshot(snapshot(durationMs = 20_000L)))
        assertNull(engine.onSnapshot(snapshot(durationMs = 20_000L, positionMs = 20_000L, atMs = 1_020_000L)))
    }

    @Test
    fun tracksAreIsolatedPerPackage() {
        val pkgA = "com.example.a"
        val pkgB = "com.example.b"
        assertNull(engine.onSnapshot(snapshot(packageName = pkgA, positionMs = 0L, atMs = 1_000_000L)))
        assertNull(engine.onSnapshot(snapshot(packageName = pkgB, positionMs = 0L, atMs = 1_000_000L)))
        assertNull(engine.onSnapshot(snapshot(packageName = pkgA, positionMs = 60_000L, atMs = 1_060_000L)))
        assertNull(engine.onSnapshot(snapshot(packageName = pkgB, positionMs = 60_000L, atMs = 1_060_000L)))

        val completedA = engine.onSnapshot(snapshot(packageName = pkgA, positionMs = 100_000L, atMs = 1_100_000L))
        assertNotNull(completedA)
        // B sigue su propia sesión: al cruzar el umbral también emite, pero por separado.
        val completedB = engine.onSnapshot(snapshot(packageName = pkgB, positionMs = 100_000L, atMs = 1_100_000L))
        assertNotNull(completedB)
        assertEquals(1_000L, completedA!!.startedAtEpochSeconds)
        assertEquals(1_000L, completedB!!.startedAtEpochSeconds)
    }

    @Test
    fun sessionsFromSamePackageAreIsolated() {
        val pkg = "com.ivor.ivormusic"
        // Dos MediaSession de la misma app (música y vídeo) no deben pisarse el tracker.
        assertNull(
            engine.onSnapshot(
                snapshot(
                    packageName = pkg,
                    sessionId = "music",
                    title = "Canción",
                    positionMs = 0L,
                    atMs = 1_000_000L,
                ),
            ),
        )
        assertNull(
            engine.onSnapshot(
                snapshot(
                    packageName = pkg,
                    sessionId = "video",
                    title = "Video",
                    positionMs = 0L,
                    atMs = 1_000_000L,
                    isPlaying = false,
                ),
            ),
        )
        // El snapshot del vídeo no cierra la sesión de música: al llegar al 50 % emite.
        val completed = engine.onSnapshot(
            snapshot(
                packageName = pkg,
                sessionId = "music",
                title = "Canción",
                positionMs = 100_000L,
                atMs = 1_100_000L,
            ),
        )
        assertNotNull(completed)
        assertEquals("Canción", completed!!.track.title)
        // Retirar el vídeo tampoco afecta a la sesión de música.
        assertNull(engine.onSessionRemoved("video"))
    }

    @Test
    fun completedTrackIsFilteredWithItsOwnMetadataNotTheNextTracks() {
        val pkg = "com.ivor.ivormusic"
        val rules = ScrobbleRulesConfig(
            rules = listOf(
                ScrobbleRule.Block(
                    id = "koda-songs-only",
                    pattern = ".*",
                    apps = setOf(pkg),
                    unlessMetadataKey = "com.ivor.ivormusic.SONG_SOURCE",
                ),
            ),
        )
        assertNull(
            engine.onSnapshot(
                snapshot(
                    packageName = pkg,
                    mediaId = "song",
                    title = "Canción",
                    metadataKeys = setOf("com.ivor.ivormusic.SONG_SOURCE"),
                    positionMs = 0L,
                    atMs = 1_000_000L,
                ),
            ),
        )
        val completed = engine.onSnapshot(
            snapshot(
                packageName = pkg,
                mediaId = "video",
                title = "Video",
                metadataKeys = emptySet(),
                positionMs = 0L,
                atMs = 1_100_000L,
            ),
        )

        assertNotNull(completed)
        assertEquals("Canción", completed!!.track.title)
        assertEquals(setOf("com.ivor.ivormusic.SONG_SOURCE"), completed.track.metadataKeys)
        val pending = rules.filterCompletedPlay(completed, profileId = "default")
        assertNotNull(pending)
        assertEquals("Canción", pending!!.title)
    }

    @Test
    fun stoppedSessionEmitsWhenThresholdWasReached() {
        assertNull(engine.onSnapshot(snapshot(positionMs = 0L, atMs = 1_000_000L)))
        // Cruza el umbral: emite aquí.
        val completed = engine.onSnapshot(snapshot(positionMs = 100_000L, atMs = 1_100_000L))
        assertNotNull(completed)
        // Al parar no se duplica.
        assertNull(engine.onSnapshot(snapshot(stopped = true, atMs = 1_101_000L)))
    }

    @Test
    fun stoppingAfterPartialPlayDoesNotEmit() {
        assertNull(engine.onSnapshot(snapshot(positionMs = 0L, atMs = 1_000_000L)))
        assertNull(engine.onSnapshot(snapshot(positionMs = 10_000L, atMs = 1_010_000L)))
        assertNull(engine.onSnapshot(snapshot(stopped = true, atMs = 1_011_000L)))
    }

    @Test
    fun stoppingAfterThreeMinutesWithoutProgressEventsEmitsWithOriginalTime() {
        assertNull(engine.onSnapshot(snapshot(positionMs = 0L, atMs = 1_000_000L)))

        val completed = engine.onSnapshot(snapshot(stopped = true, atMs = 1_180_000L))

        assertNotNull(completed)
        val pending = completed!!.toPendingScrobble()
        assertEquals(180L, pending.durationSeconds)
        assertEquals(1_000L, pending.time)
    }

    @Test
    fun pendingScrobbleCarriesCapturedProfileId() {
        assertNull(engine.onSnapshot(snapshot(positionMs = 0L, atMs = 1_000_000L)))
        val completed = engine.onSnapshot(snapshot(positionMs = 100_000L, atMs = 1_100_000L))

        assertNotNull(completed)
        assertEquals("default", completed!!.toPendingScrobble().profileId)
        assertEquals("p-casa", completed.toPendingScrobble(profileId = "p-casa").profileId)
    }

    @Test
    fun removingSessionClosesTrackerWithoutCreditingUnobservedTime() {
        val pkg = "com.example.music"
        assertNull(engine.onSnapshot(snapshot(packageName = pkg, positionMs = 0L, atMs = 1_000_000L)))
        assertNull(engine.onSnapshot(snapshot(packageName = pkg, positionMs = 30_000L, atMs = 1_030_000L)))

        assertNull(engine.onSessionRemoved(pkg))

        // Si el tracker siguiera vivo, este stopped acreditaría 150 s no observados y emitiría.
        assertNull(engine.onSnapshot(snapshot(packageName = pkg, stopped = true, atMs = 1_180_000L)))
    }

    @Test
    fun localPlaybackStillScrobblesWithRemoteIgnoreEnabled() {
        assertNull(
            engine.onSnapshot(
                snapshot(positionMs = 0L, atMs = 1_000_000L, isRemote = false),
                ignoreRemotePlayback = true,
            ),
        )
        val completed = engine.onSnapshot(
            snapshot(positionMs = 100_000L, atMs = 1_100_000L, isRemote = false),
            ignoreRemotePlayback = true,
        )
        assertNotNull(completed)
        assertEquals("Canción", completed!!.track.title)
    }

    @Test
    fun remotePlaybackIsIgnoredWhenSettingEnabled() {
        assertNull(
            engine.onSnapshot(
                snapshot(positionMs = 0L, atMs = 1_000_000L, isRemote = true),
                ignoreRemotePlayback = true,
            ),
        )
        assertNull(
            engine.onSnapshot(
                snapshot(positionMs = 100_000L, atMs = 1_100_000L, isRemote = true),
                ignoreRemotePlayback = true,
            ),
        )
        assertNull(engine.msUntilThreshold("com.example.music", 1_101_000L))
    }

    @Test
    fun remotePlaybackCountsWhenIgnoreSettingDisabled() {
        assertNull(
            engine.onSnapshot(
                snapshot(positionMs = 0L, atMs = 1_000_000L, isRemote = true),
                ignoreRemotePlayback = false,
            ),
        )
        val completed = engine.onSnapshot(
            snapshot(positionMs = 100_000L, atMs = 1_100_000L, isRemote = true),
            ignoreRemotePlayback = false,
        )
        assertNotNull(completed)
    }

    @Test
    fun switchingToRemoteMidTrackDoesNotAddRemoteTime() {
        val durationMs = 200_000L
        assertNull(
            engine.onSnapshot(
                snapshot(durationMs = durationMs, positionMs = 0L, atMs = 1_000_000L),
            ),
        )
        assertNull(
            engine.onSnapshot(
                snapshot(durationMs = durationMs, positionMs = 10_000L, atMs = 1_010_000L),
            ),
        )
        // Cambio a remoto (Spotify Connect/Cast) en mitad de pista: se congela el tiempo local.
        assertNull(
            engine.onSnapshot(
                snapshot(
                    durationMs = durationMs,
                    positionMs = 10_000L,
                    atMs = 1_010_000L,
                    isRemote = true,
                ),
                ignoreRemotePlayback = true,
            ),
        )
        // 100 s en remoto no deben sumar; al volver a local no se cruza el umbral.
        assertNull(
            engine.onSnapshot(
                snapshot(
                    durationMs = durationMs,
                    positionMs = 110_000L,
                    atMs = 1_110_000L,
                    isRemote = false,
                ),
                ignoreRemotePlayback = true,
            ),
        )
        // Solo los 10 s locales de antes + 89 s locales nuevos aún no llegan a 100 s.
        assertNull(
            engine.onSnapshot(
                snapshot(
                    durationMs = durationMs,
                    positionMs = 199_000L,
                    atMs = 1_199_000L,
                    isRemote = false,
                ),
                ignoreRemotePlayback = true,
            ),
        )
        // Al completar 90 s locales (10 + 90 = 100) sí emite.
        val completed = engine.onSnapshot(
            snapshot(
                durationMs = durationMs,
                positionMs = 200_000L,
                atMs = 1_200_000L,
                isRemote = false,
            ),
            ignoreRemotePlayback = true,
        )
        assertNotNull(completed)
    }

    @Test
    fun removingOneSessionWithTimestampCreditsElapsedClock() {
        assertNull(
            engine.onSnapshot(
                snapshot(
                    durationMs = 200_000L,
                    positionMs = 0L,
                    atMs = 1_000_000L,
                ),
            ),
        )
        val completed = engine.onSessionRemoved(
            sessionId = "com.example.music",
            atEpochMillis = 1_120_000L,
        )
        assertNotNull(completed)
        assertEquals(120_000L, completed!!.playedMs)
    }

    @Test
    fun removingOneSessionKeepsOthersAndReregisteringRemovedStartsFresh() {
        val pkgA = "com.example.a"
        val pkgB = "com.example.b"
        val durationMs = 100_000L
        assertNull(
            engine.onSnapshot(
                snapshot(packageName = pkgA, durationMs = durationMs, positionMs = 0L, atMs = 1_000_000L),
            ),
        )
        assertNull(
            engine.onSnapshot(
                snapshot(packageName = pkgB, durationMs = durationMs, positionMs = 0L, atMs = 1_000_000L),
            ),
        )
        assertNull(
            engine.onSnapshot(
                snapshot(packageName = pkgA, durationMs = durationMs, positionMs = 40_000L, atMs = 1_040_000L),
            ),
        )
        assertNull(
            engine.onSnapshot(
                snapshot(packageName = pkgB, durationMs = durationMs, positionMs = 30_000L, atMs = 1_030_000L),
            ),
        )

        assertNull(engine.onSessionRemoved(pkgA))
        // B sigue viva con sus 30 s acumulados: cruza el umbral a los 50 s.
        assertNotNull(
            engine.onSnapshot(
                snapshot(packageName = pkgB, durationMs = durationMs, positionMs = 50_000L, atMs = 1_050_000L),
            ),
        )
        // A reaparece a mitad de pista: empieza de cero, sin acreditar los 60 s ausentes.
        assertNull(
            engine.onSnapshot(
                snapshot(packageName = pkgA, durationMs = durationMs, positionMs = 40_000L, atMs = 1_100_000L),
            ),
        )
        assertNull(
            engine.onSnapshot(
                snapshot(packageName = pkgA, durationMs = durationMs, positionMs = 80_000L, atMs = 1_140_000L),
            ),
        )
    }
}
