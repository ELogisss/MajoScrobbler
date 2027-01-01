package dev.elogisss.majoscrobbler

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TestBuildTest {
    @Test
    fun onlyThePreviewIdIsATestBuild() {
        assertTrue(isTestBuild("dev.elogisss.majoscrobbler.prueba"))
        assertFalse(isTestBuild(MAIN_APP_ID))
    }
}
