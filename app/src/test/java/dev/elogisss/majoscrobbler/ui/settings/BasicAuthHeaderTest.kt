package dev.elogisss.majoscrobbler.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class BasicAuthHeaderTest {
    @Test
    fun basicAuthAddsAuthorizationHeaderToSameList() {
        val headers = emptyList<HeaderDraft>().withBasicAuth("user", "pass")

        assertEquals(1, headers.size)
        assertEquals("Authorization", headers.single().name)
        assertEquals("Basic dXNlcjpwYXNz", headers.single().value)
    }

    @Test
    fun basicAuthReplacesExistingAuthorizationIgnoringCase() {
        val existing = listOf(
            HeaderDraft("X-Token", "token"),
            HeaderDraft("authorization", "Bearer antiguo"),
        )

        val headers = existing.withBasicAuth("user", "pass")

        assertEquals(2, headers.size)
        assertEquals("X-Token", headers[0].name)
        assertEquals("Authorization", headers[1].name)
        assertEquals("Basic dXNlcjpwYXNz", headers[1].value)
    }

    @Test
    fun blankUserLeavesHeadersUntouched() {
        val existing = listOf(HeaderDraft("X-Token", "token"))

        assertEquals(existing, existing.withBasicAuth("", "pass"))
    }
}
