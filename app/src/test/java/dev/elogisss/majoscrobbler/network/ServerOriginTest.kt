package dev.elogisss.majoscrobbler.network

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerOriginTest {
    @Test
    fun sameOriginIgnoresPathQueryAndDefaultPort() {
        assertFalse(ServerOrigin.changed("https://maloja.example", "https://maloja.example/"))
        assertFalse(ServerOrigin.changed("https://maloja.example", "https://maloja.example:443"))
        assertFalse(ServerOrigin.changed("https://maloja.example/old", "https://maloja.example/new?x=1"))
        assertFalse(ServerOrigin.changed("http://maloja.example", "http://maloja.example:80/path"))
    }

    @Test
    fun changedDetectsSchemeHostAndPort() {
        assertTrue(ServerOrigin.changed("https://maloja.example", "http://maloja.example"))
        assertTrue(ServerOrigin.changed("https://maloja.example", "https://otro.example"))
        assertTrue(ServerOrigin.changed("https://maloja.example", "https://maloja.example:8443"))
    }

    @Test
    fun validNextWithBlankOrInvalidPreviousIsAChange() {
        assertTrue(ServerOrigin.changed("", "https://maloja.example"))
        assertTrue(ServerOrigin.changed("no-es-url", "https://maloja.example"))
        assertTrue(ServerOrigin.changed("   ", "http://maloja.example"))
    }

    @Test
    fun invalidOrBlankNextIsNotAChange() {
        assertFalse(ServerOrigin.changed("https://maloja.example", ""))
        assertFalse(ServerOrigin.changed("https://maloja.example", "x"))
        assertFalse(ServerOrigin.changed("no-es-url", "otra-cosa"))
    }
}
