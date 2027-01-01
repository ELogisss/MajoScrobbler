package dev.elogisss.majoscrobbler.ui.status

import dev.elogisss.majoscrobbler.detection.ScrobblerProblem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ScrobblerStatusViewModelTest {
    @Test
    fun `desconectado emite comprobando al instante y desconectado tras el margen`() = runTest {
        val states = mutableListOf<ScrobblerConnectionState>()
        val job = launch {
            scrobblerConnectionState(flowOf(false), graceMs = 5_000L).toList(states)
        }

        runCurrent()
        assertEquals(listOf(ScrobblerConnectionState.CHECKING), states)

        advanceTimeBy(4_999L)
        runCurrent()
        assertEquals(listOf(ScrobblerConnectionState.CHECKING), states)

        advanceTimeBy(1L)
        runCurrent()
        assertEquals(
            listOf(
                ScrobblerConnectionState.CHECKING,
                ScrobblerConnectionState.DISCONNECTED,
            ),
            states,
        )
        job.cancel()
    }

    @Test
    fun `conectado emite conectado al instante`() = runTest {
        val states = mutableListOf<ScrobblerConnectionState>()
        val job = launch {
            scrobblerConnectionState(flowOf(true), graceMs = 5_000L).toList(states)
        }

        runCurrent()
        assertEquals(listOf(ScrobblerConnectionState.CONNECTED), states)
        job.cancel()
    }

    @Test
    fun `sin acceso el problema es inmediato aunque la conexion este en comprobacion`() {
        assertEquals(
            ScrobblerProblem.NO_ACCESS,
            scrobblerStatusProblem(
                accessGranted = false,
                connection = ScrobblerConnectionState.CHECKING,
                serverConfigured = true,
            ),
        )
        assertNull(
            scrobblerStatusProblem(
                accessGranted = true,
                connection = ScrobblerConnectionState.CHECKING,
                serverConfigured = true,
            ),
        )
        assertEquals(
            ScrobblerProblem.DISCONNECTED,
            scrobblerStatusProblem(
                accessGranted = true,
                connection = ScrobblerConnectionState.DISCONNECTED,
                serverConfigured = true,
            ),
        )
        assertEquals(
            ScrobblerProblem.NO_SERVER,
            scrobblerStatusProblem(
                accessGranted = true,
                connection = ScrobblerConnectionState.CONNECTED,
                serverConfigured = false,
            ),
        )
        assertNull(
            scrobblerStatusProblem(
                accessGranted = true,
                connection = ScrobblerConnectionState.CONNECTED,
                serverConfigured = true,
            ),
        )
    }
}
