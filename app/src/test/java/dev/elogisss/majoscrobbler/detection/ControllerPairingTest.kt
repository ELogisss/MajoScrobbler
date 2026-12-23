package dev.elogisss.majoscrobbler.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ControllerPairingTest {
    private data class FakeController(
        val packageName: String,
        val sessionToken: String,
    )

    private fun registered(controller: FakeController, sessionId: String) =
        RegisteredSession(
            controller = controller,
            sessionKey = controller.sessionToken,
            sessionId = sessionId,
        )

    @Test
    fun samePackageSessionsReorderedWithNewWrappersKeepTheirSessionIds() {
        val pkg = "com.ivor.ivormusic"
        val music = FakeController(pkg, "token-music")
        val video = FakeController(pkg, "token-video")
        val current = listOf(
            registered(music, "session-1"),
            registered(video, "session-2"),
        )
        // Android entrega objetos MediaController nuevos en cada aviso y puede cambiar el orden.
        val musicAgain = FakeController(pkg, "token-music")
        val videoAgain = FakeController(pkg, "token-video")

        val pairing = pairControllers(
            current = current,
            next = listOf(videoAgain, musicAgain),
            sessionKey = { it.sessionToken },
        )

        assertTrue(pairing.removed.isEmpty())
        val musicMatch = pairing.matches.single { it.incoming === musicAgain }
        val videoMatch = pairing.matches.single { it.incoming === videoAgain }
        assertEquals("session-1", musicMatch.existing?.sessionId)
        assertEquals("session-2", videoMatch.existing?.sessionId)
    }

    @Test
    fun differentTokenInSamePackageIsNewSessionAndRemovesOldOne() {
        val pkg = "com.ivor.ivormusic"
        val old = FakeController(pkg, "token-1")
        val replacement = FakeController(pkg, "token-2")
        val current = listOf(registered(old, "session-1"))

        val pairing = pairControllers(
            current = current,
            next = listOf(replacement),
            sessionKey = { it.sessionToken },
        )

        assertNull(pairing.matches.single().existing)
        assertEquals(listOf("session-1"), pairing.removed.map { it.sessionId })
    }
}
