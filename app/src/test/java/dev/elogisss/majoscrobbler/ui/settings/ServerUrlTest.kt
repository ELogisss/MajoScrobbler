package dev.elogisss.majoscrobbler.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerUrlTest {
    @Test
    fun acceptsHttpAndHttpsWithHost() {
        assertTrue(isValidServerUrl("https://maloja.example"))
        assertTrue(isValidServerUrl("http://192.168.1.20:8096"))
        assertTrue(isValidServerUrl("https://maloja.example/"))
        assertTrue(isValidServerUrl("https://maloja.example/subpath"))
    }

    @Test
    fun trimsSurroundingSpaces() {
        assertEquals("https://maloja.example", normalizeServerUrl("  https://maloja.example  "))
        assertTrue(isValidServerUrl("  https://maloja.example  "))
    }

    @Test
    fun rejectsWrongSchemeMissingHostOrEmbeddedSpaces() {
        assertFalse(isValidServerUrl("fhttps://maloja.example"))
        assertFalse(isValidServerUrl("maloja.example"))
        assertFalse(isValidServerUrl("ftp://maloja.example"))
        assertFalse(isValidServerUrl("https://"))
        assertFalse(isValidServerUrl("https:///path"))
        assertFalse(isValidServerUrl("https://maloja.example/a b"))
        assertFalse(isValidServerUrl(""))
        assertFalse(isValidServerUrl("   "))
    }

    @Test
    fun rejectsQueryAndFragment() {
        assertFalse(isValidServerUrl("https://maloja.example?x=1"))
        assertFalse(isValidServerUrl("https://maloja.example#frag"))
    }
}
