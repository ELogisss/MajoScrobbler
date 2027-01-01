package dev.elogisss.majoscrobbler.detection

import org.junit.Assert.assertEquals
import org.junit.Test

class ListenerRebinderTest {
    private var granted = true
    private var connected = false
    private var rebinds = 0
    private var toggles = 0
    private var finished = 0
    private val scheduled = mutableListOf<() -> Unit>()

    private val rebinder = ListenerRebinder(
        isAccessGranted = { granted },
        isConnected = { connected },
        requestRebind = { rebinds++ },
        toggleComponent = { toggles++ },
        schedule = { _, action -> scheduled += action },
    )

    private fun runScheduled() {
        val actions = scheduled.toList()
        scheduled.clear()
        actions.forEach { it() }
    }

    @Test
    fun `sin permiso o ya conectado no hace nada`() {
        granted = false
        rebinder.ensureConnected { finished++ }
        granted = true
        connected = true
        rebinder.ensureConnected { finished++ }

        assertEquals(0, rebinds)
        assertEquals(0, scheduled.size)
        assertEquals(2, finished)
    }

    @Test
    fun `si el reenlace funciona no reinicia el componente`() {
        rebinder.ensureConnected { finished++ }
        connected = true
        runScheduled()

        assertEquals(1, rebinds)
        assertEquals(0, toggles)
        assertEquals(1, finished)
    }

    @Test
    fun `si sigue desconectado reinicia el componente una sola vez`() {
        rebinder.ensureConnected()
        rebinder.ensureConnected()
        runScheduled()

        assertEquals(1, toggles)
        assertEquals(2, rebinds)
    }
}
