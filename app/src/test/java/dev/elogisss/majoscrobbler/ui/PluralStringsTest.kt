package dev.elogisss.majoscrobbler.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PluralStringsTest {
    private val resources = ApplicationProvider.getApplicationContext<Context>().resources

    @Test
    fun scrobbleCountsUseSingularAndLowercase() {
        val historyOne = resources.getQuantityString(R.plurals.history_scrobble_count, 1, 1)
        val historyTwo = resources.getQuantityString(R.plurals.history_scrobble_count, 2, 2)
        assertEquals("1 scrobble", historyOne)
        assertEquals("2 scrobbles", historyTwo)

        val chartsOne = resources.getQuantityString(R.plurals.charts_scrobbles, 1, 1)
        val chartsTwo = resources.getQuantityString(R.plurals.charts_scrobbles, 2, 2)
        assertEquals("1 scrobble", chartsOne)
        assertEquals("2 scrobbles", chartsTwo)
        assertFalse(chartsOne.contains("Scrobbles"))
    }

    @Test
    fun albumlessCountUsesCanciones() {
        assertEquals(
            "1 canción",
            resources.getQuantityString(R.plurals.albumless_tracks_count, 1, 1),
        )
        assertEquals(
            "2 canciones",
            resources.getQuantityString(R.plurals.albumless_tracks_count, 2, 2),
        )
        assertTrue(resources.getString(R.string.albumless_tracks_title).contains("Canciones"))
    }

    @Test
    fun updatedSpanishCopyIsConsistent() {
        assertEquals("Rendimiento", resources.getString(R.string.insights_title_performance))
        assertEquals("Ver Rendimiento", resources.getString(R.string.insights_switch_performance))
        assertEquals("Scrobble", resources.getString(R.string.manual_scrobble_submit))
        assertEquals(
            "Mismos artistas en el álbum",
            resources.getString(R.string.manual_scrobble_album_artists_fallback),
        )
        assertEquals("Días", resources.getString(R.string.home_pulse_day))
        assertEquals("Semanas", resources.getString(R.string.home_pulse_week))
        assertEquals("Meses", resources.getString(R.string.home_pulse_month))
        assertEquals("Años", resources.getString(R.string.home_pulse_year))
        assertEquals("Filtrar historial", resources.getString(R.string.history_search_label))
    }
}
