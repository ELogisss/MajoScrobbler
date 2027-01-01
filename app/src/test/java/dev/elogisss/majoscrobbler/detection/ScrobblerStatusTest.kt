package dev.elogisss.majoscrobbler.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScrobblerStatusTest {
    @Test
    fun `el problema mas bloqueante tiene prioridad`() {
        assertEquals(ScrobblerProblem.NO_ACCESS, scrobblerProblem(false, false, false))
        assertEquals(ScrobblerProblem.DISCONNECTED, scrobblerProblem(true, false, false))
        assertEquals(ScrobblerProblem.NO_SERVER, scrobblerProblem(true, true, false))
        assertNull(scrobblerProblem(true, true, true))
    }
}
